"""
RAG 问答用例编排（Application Service）。

编排顺序：解析会话标识 → 检索 → LLM 补全 → 持久化会话状态。
流式路径通过 ``stream_chat_events`` 产出标准 SSE 信封，由基础设施层编码为字节流。
不包含 HTTP/gRPC 协议细节，下游故障以 ``ServiceError`` 向上抛出或在 SSE 中 ``error`` 事件体现。
"""
import json
from collections.abc import Iterator
from datetime import UTC, datetime
from time import perf_counter
from uuid import uuid4

# 数据结构与协议定义
from app.contracts.schemas import (
    AgentSession,
    ChatRequest,
    ChatResponse,
    Citation,
    SseEnvelope,
    SseEventType,
    TokenUsage,
)
# 统一错误体系
from app.core.errors import ErrorCode, ServiceError
# 请求上下文（链路追踪、租户、用户）
from app.core.trace import RequestContext
# 领域依赖端口（依赖倒置，不依赖具体实现）
from app.domain.ports import (
    LlmRouterGateway,
    RetrievalGateway,
    SessionStore,
    SseEventPublisher,
)


class AgentRuntimeService:
    """
    Agent Runtime 核心业务用例服务。
    职责：编排 RAG 问答全流程，支持同步/流式两种模式，管理会话生命周期。
    遵循整洁架构：只依赖抽象端口，不依赖具体基础设施。

    Attributes:
        retrieval_gateway: 检索服务抽象端口
        llm_gateway: LLM 模型路由抽象端口
        session_store: 会话存储抽象端口（Redis/内存）
        event_publisher: SSE 事件发布器
        session_ttl_seconds: 会话过期时间
    """

    def __init__(
        self,
        *,
        retrieval_gateway: RetrievalGateway,
        llm_gateway: LlmRouterGateway,
        session_store: SessionStore,
        event_publisher: SseEventPublisher,
        session_ttl_seconds: int,
    ) -> None:
        """注入全部出站端口与会话 TTL（由 ``dependencies`` 按配置组装）。"""
        # 依赖注入：检索网关
        self.retrieval_gateway = retrieval_gateway
        # 依赖注入：LLM 路由网关
        self.llm_gateway = llm_gateway
        # 依赖注入：会话存储
        self.session_store = session_store
        # 依赖注入：SSE 事件发布器
        self.event_publisher = event_publisher
        # 会话 TTL 配置
        self.session_ttl_seconds = session_ttl_seconds

    def _resolve_session_identity(self, payload: ChatRequest) -> tuple[str, str | None]:
        """
        解析并确定本次请求的会话标识。
        必须传入 session_id 或 conversation_id 至少一个，否则抛出参数校验异常。

        Args:
            payload: 前端聊天请求体

        Returns:
            session_id, conversation_id

        Raises:
            ServiceError: 缺少必要标识
        """
        # 优先使用传入的 session_id
        if payload.session_id is not None:
            return str(payload.session_id), payload.conversation_id
        # 无 session_id 则使用 conversation_id 作为会话唯一标识
        if payload.conversation_id:
            return payload.conversation_id, payload.conversation_id
        # 两者都缺失，参数非法
        raise ServiceError(
            code=ErrorCode.VALIDATION_ERROR,
            message="conversation_id or session_id must be provided by chat-bff",
            status_code=400,
            details={"field": "conversation_id"},
        )

    def _store_session(
        self,
        *,
        session_id: str,
        conversation_id: str | None,
        payload: ChatRequest,
        context: RequestContext,
    ) -> AgentSession:
        """
        构建并持久化会话状态到存储层。
        记录用户问题、领域、轮次等上下文，用于多轮对话恢复。

        Args:
            session_id: 会话ID
            conversation_id: 对话ID
            payload: 请求体
            context: 请求上下文

        Returns:
            持久化后的 AgentSession
        """
        session = AgentSession(
            session_id=session_id,
            conversation_id=conversation_id,
            kb_id=str(payload.kb_id),
            user_id=context.user_id or "system",
            # 序列化 LangGraph 状态元数据
            langgraph_state=json.dumps(
                {
                    "last_query": payload.query,
                    "domain_id": context.domain_id,
                    "turn_id": payload.turn_id,
                    "metadata": payload.metadata,
                }
            ),
            ttl_seconds=self.session_ttl_seconds,
            created_at=datetime.now(UTC),
            turn_id=payload.turn_id,
        )
        # 写入会话存储
        self.session_store.put(session, context)
        return session

    def complete_chat(self, payload: ChatRequest, context: RequestContext) -> ChatResponse:
        """
        同步阻塞式问答接口。
        流程：解析会话 → 检索 → LLM 生成 → 保存会话 → 返回完整应答。

        Args:
            payload: 聊天请求
            context: 请求上下文

        Returns:
            完整 ChatResponse
        """
        started = perf_counter()
        # 解析会话标识
        session_id, conversation_id = self._resolve_session_identity(payload)
        # 执行知识库检索
        retrieval_response = self.retrieval_gateway.search(payload, context)
        # 转换为引用片段
        citations = [Citation.from_chunk(chunk) for chunk in retrieval_response.results]
        # 调用 LLM 生成答案
        llm_result = self.llm_gateway.complete(payload, citations, context)
        # 持久化会话
        self._store_session(
            session_id=session_id,
            conversation_id=conversation_id,
            payload=payload,
            context=context,
        )
        # 构建并返回响应
        return ChatResponse(
            conversation_id=conversation_id,
            session_id=_optional_int(payload.session_id or session_id),
            turn_id=payload.turn_id,
            message_id=_message_id(payload),
            answer=llm_result.answer,
            citations=citations,
            token_count=TokenUsage(
                input=llm_result.usage.input,
                output=llm_result.usage.output
            ),
            latency_ms=int((perf_counter() - started) * 1000),
            model=llm_result.model,
            finish_reason=llm_result.finish_reason,
            trace_id=context.trace_id,
        )

    def stream_chat(self, payload: ChatRequest, context: RequestContext) -> Iterator[bytes]:
        """
        流式应答外层包装：生成 SSE 字节流，供 FastAPI StreamingResponse 使用。
        直接返回可迭代的字节流。
        """
        for envelope in self.stream_chat_events(payload, context):
            yield self.event_publisher.publish(envelope)

    def stream_chat_events(self, payload: ChatRequest, context: RequestContext) -> Iterator[SseEnvelope]:
        """
        核心流式事件生成器。
        产出标准 SSE 事件序列：开始 → 检索开始 → 检索完成 → 引用 → 流式 Token → 完成/错误。
        所有异常都封装为 ERROR 事件，保证流不中断。

        Args:
            payload: 聊天请求
            context: 请求上下文

        Yields:
            SseEnvelope: 标准事件信封
        """
        started = perf_counter()
        session_id, conversation_id = self._resolve_session_identity(payload)
        sequence = 0  # 事件序号，保证客户端有序

        # 内部工具函数：生成带有序号的 SSE 信封
        def emit(event_type: SseEventType, data: dict[str, object]) -> SseEnvelope:
            nonlocal sequence
            envelope = self._event(
                event_type,
                session_id=session_id,
                conversation_id=conversation_id,
                context=context,
                sequence=sequence,
                data=data,
            )
            sequence += 1
            return envelope

        try:
            # 1. 通知请求已接收
            yield emit(
                SseEventType.START,
                {
                    "message": "accepted",
                    "query_length": len(payload.query),
                    "turn_id": payload.turn_id,
                },
            )

            # 2. 通知检索开始
            yield emit(
                SseEventType.RETRIEVAL_START,
                {
                    "top_k": payload.top_k,
                    "threshold": payload.retrieval_threshold,
                },
            )

            # 3. 执行检索
            retrieval_response = self.retrieval_gateway.search(payload, context)
            yield emit(
                SseEventType.RETRIEVAL_DONE,
                {
                    "hits": len(retrieval_response.results),
                    "latency_ms": retrieval_response.latency_ms,
                    "warnings": retrieval_response.warnings,
                },
            )

            # 4. 推送引用片段
            citations = [Citation.from_chunk(chunk) for chunk in retrieval_response.results]
            for citation in citations:
                yield emit(SseEventType.CITATION, citation.model_dump(mode="json"))

            # 5. 调用 LLM 并按下游真实流式 token 输出
            answer_parts: list[str] = []
            provider: str | None = None
            model: str | None = None
            finish_reason = "stop"
            usage = TokenUsage(input=0, output=0)
            token_index = 0
            for chunk in self.llm_gateway.stream_complete(payload, citations, context):
                if chunk.provider:
                    provider = chunk.provider
                if chunk.model:
                    model = chunk.model
                if chunk.finish_reason:
                    finish_reason = chunk.finish_reason
                if chunk.usage:
                    usage = chunk.usage
                if not chunk.text:
                    continue
                answer_parts.append(chunk.text)
                yield emit(
                    SseEventType.TOKEN,
                    {
                        "text": chunk.text,
                        "index": token_index,
                    },
                )
                token_index += 1

            # 6. 持久化会话
            self._store_session(
                session_id=session_id,
                conversation_id=conversation_id,
                payload=payload,
                context=context,
            )

            # 7. 推送最终应答
            response = ChatResponse(
                conversation_id=conversation_id,
                session_id=_optional_int(payload.session_id or session_id),
                turn_id=payload.turn_id,
                message_id=_message_id(payload),
                answer="".join(answer_parts),
                citations=citations,
                token_count=usage,
                latency_ms=int((perf_counter() - started) * 1000),
                model=model,
                finish_reason=finish_reason,
                trace_id=context.trace_id,
            )
            yield emit(SseEventType.DONE, response.model_dump(mode="json"))

        # 业务异常：转为 SSE 错误事件
        except ServiceError as exc:
            yield emit(
                SseEventType.ERROR,
                {
                    "code": exc.code,
                    "message": exc.message,
                    "retryable": exc.retryable,
                    "details": exc.details,
                },
            )
        # 系统未知异常：兜底封装
        except Exception as exc:
            service_error = ServiceError(
                code=ErrorCode.INTERNAL_ERROR,
                message="unexpected agent runtime error",
                status_code=500,
                details={"error": str(exc)},
            )
            yield emit(
                SseEventType.ERROR,
                {
                    "code": service_error.code,
                    "message": service_error.message,
                    "retryable": service_error.retryable,
                    "details": service_error.details,
                },
            )

    def _event(
        self,
        event_type: SseEventType,
        *,
        session_id: str,
        conversation_id: str | None,
        context: RequestContext,
        sequence: int,
        data: dict[str, object],
    ) -> SseEnvelope:
        """
        构建标准 SSE 事件信封。
        统一携带 trace、会话、时间、序号，便于日志与排障。
        """
        return SseEnvelope(
            type=event_type,
            trace_id=context.trace_id,
            session_id=session_id,
            conversation_id=conversation_id,
            sequence=sequence,
            timestamp=datetime.now(UTC),
            data=data,
        )

    def get_session(self, session_id: str, context: RequestContext) -> AgentSession:
        """
        查询会话状态。
        不存在时由底层存储抛出 NOT_FOUND 异常。
        """
        return self.session_store.get(session_id, context)

    def delete_session(self, session_id: str, context: RequestContext) -> None:
        """
        删除指定会话（租户隔离安全）。
        """
        self.session_store.delete(session_id, context)


# ------------------------------
# 工具函数（内部辅助）
# ------------------------------

def _message_id(payload: ChatRequest) -> str:
    """生成消息唯一 ID：优先使用轮次 ID，否则生成 UUID"""
    if payload.turn_id is not None:
        return str(payload.turn_id)
    return str(uuid4())


def _optional_int(value: str | int | None) -> int | None:
    """安全转换为可选整数，失败返回 None"""
    if value is None:
        return None
    try:
        return int(value)
    except (TypeError, ValueError):
        return None


def _legacy_tokenizer_removed(answer: str) -> list[str]:
    """
    将答案切分为细粒度流式 Token 片段。
    按单词/空格/换行分割，实现更顺滑的前端渲染效果。
    """
    return [answer]

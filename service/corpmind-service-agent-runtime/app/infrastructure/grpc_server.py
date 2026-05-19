"""gRPC 服务适配：``AgentRuntimeService`` Proto 与 HTTP 用例复用。

实现 ``docs/proto/rag.proto`` 中的 ``StreamChat`` / ``CompleteChat`` / 会话 RPC；
元数据中的 ``x-domain-id`` 与 HTTP 头语义等价。
"""

from __future__ import annotations

import logging
from concurrent.futures import ThreadPoolExecutor
from contextlib import suppress
from dataclasses import dataclass
from typing import Any
from uuid import uuid4

from app.application.service import AgentRuntimeService
from app.contracts.grpc import GeneratedGrpcModules, load_generated_modules
from app.contracts.schemas import AgentSession, ChatRequest, ChatResponse, Citation, SseEnvelope, SseEventType
from app.core.config import Settings
from app.core.errors import ErrorCode, ServiceError
from app.core.trace import RequestContext

LOGGER = logging.getLogger(__name__)


@dataclass
class GrpcServerState:
    """gRPC 进程侧状态（供 ``/health`` 上报）。"""

    status: str = "not_started"
    detail: str | None = None


class GrpcServerManager:
    """在 FastAPI lifespan 内启动/停止 gRPC Server（线程池 + 非 TLS）。"""

    def __init__(self, *, service: AgentRuntimeService, settings: Settings) -> None:
        self.service = service
        self.settings = settings
        self.state = GrpcServerState(status="disabled" if not settings.GRPC_ENABLED else "not_started")
        self._server: Any | None = None

    async def start(self) -> None:
        """异步启动 gRPC（实际 listen 在 grpc 线程池内，不阻塞事件循环太久）。"""
        if not self.settings.GRPC_ENABLED:
            return

        try:
            import grpc

            modules = load_generated_modules()
        except ImportError as exc:  # pragma: no cover - dependency availability is environment-specific
            self.state = GrpcServerState(status="missing_dependency", detail=str(exc))
            LOGGER.warning("gRPC server disabled: %s", exc)
            return

        servicer = AgentRuntimeGrpcServicer(service=self.service, grpc_module=grpc, modules=modules)
        # 线程池处理同步 RPC；与 FastAPI 异步协程并存
        server = grpc.server(ThreadPoolExecutor(max_workers=8))
        modules.rag_pb2_grpc.add_AgentRuntimeServiceServicer_to_server(servicer, server)
        server.add_insecure_port(f"[::]:{self.settings.GRPC_PORT}")
        server.start()
        self._server = server
        self.state = GrpcServerState(status="running", detail=f"listening on {self.settings.GRPC_PORT}")
        LOGGER.info("Agent-Runtime gRPC server started on port %s", self.settings.GRPC_PORT)

    async def stop(self) -> None:
        """优雅停止，最多等待 grace 秒（失败则抑制异常）。"""
        if self._server is None:
            return
        with suppress(Exception):  # pragma: no cover - shutdown is best-effort
            self._server.stop(grace=5).wait()
        self.state = GrpcServerState(status="stopped")
        self._server = None


class AgentRuntimeGrpcServicer:
    """Proto Servicer：将 gRPC 消息与 ``RequestContext`` 转为应用层调用。"""

    def __init__(self, *, service: AgentRuntimeService, grpc_module: Any, modules: GeneratedGrpcModules) -> None:
        self.service = service
        self.grpc = grpc_module
        self.rag_pb2 = modules.rag_pb2
        self.rag_pb2_grpc = modules.rag_pb2_grpc

    def StreamChat(self, request: Any, context: Any):
        """服务端流式 RPC：复用 ``stream_chat_events`` 并映射为 Proto 事件。"""
        try:
            payload, request_context = self._chat_request_from_proto(request)
            for envelope in self.service.stream_chat_events(payload, request_context):
                yield self._stream_event_to_proto(envelope, turn_id=payload.turn_id)
        except ServiceError as exc:
            context.abort(_grpc_status(self.grpc, exc.code), exc.message)

    def CompleteChat(self, request: Any, context: Any):
        """一元 RPC：与 HTTP ``/chat/completions`` 等价。"""
        try:
            payload, request_context = self._chat_request_from_proto(request)
            response = self.service.complete_chat(payload, request_context)
            return self._chat_response_to_proto(response)
        except ServiceError as exc:
            context.abort(_grpc_status(self.grpc, exc.code), exc.message)

    def GetSession(self, request: Any, context: Any):
        """从 gRPC metadata 解析租户后查询会话。"""
        try:
            request_context = _context_from_metadata(context)
            session = self.service.get_session(str(request.session_id), request_context)
            return self._session_to_proto(session)
        except ServiceError as exc:
            context.abort(_grpc_status(self.grpc, exc.code), exc.message)

    def DeleteSession(self, request: Any, context: Any):
        """删除会话并返回 ``deleted=true``。"""
        try:
            request_context = _context_from_metadata(context)
            self.service.delete_session(str(request.session_id), request_context)
            return self.rag_pb2.DeleteSessionResponse(deleted=True)
        except ServiceError as exc:
            context.abort(_grpc_status(self.grpc, exc.code), exc.message)

    def _chat_request_from_proto(self, request: Any) -> tuple[ChatRequest, RequestContext]:
        """Proto ``ChatRequest`` + 内嵌 context → Pydantic 与 ``RequestContext``。"""
        metadata = {}
        if getattr(request, "metadata", None) is not None:
            from google.protobuf.json_format import MessageToDict

            metadata = MessageToDict(request.metadata)
        request_context = RequestContext(
            domain_id=request.context.auth.domain_id,
            user_id=request.context.auth.user_id or None,
            trace_id=request.context.trace.trace_id or str(uuid4()),
            request_id=request.context.trace.request_id or str(uuid4()),
            headers=dict(request.context.headers),
        )
        payload = ChatRequest(
            query=request.query,
            kb_id=str(request.kb_id),
            session_id=request.session_id.value if request.HasField("session_id") else None,
            turn_id=request.turn_id.value if request.HasField("turn_id") else None,
            stream=request.stream,
            top_k=request.top_k,
            retrieval_threshold=request.retrieval_threshold,
            enable_rewrite=request.enable_rewrite,
            enable_rerank=request.enable_rerank,
            enable_agent=request.enable_agent,
            metadata=metadata,
        )
        return payload, request_context

    def _stream_event_to_proto(self, envelope: SseEnvelope, *, turn_id: int | None):
        """将 SSE 信封 oneof 映射到 ``ChatStreamEvent`` 各分支字段。"""
        from google.protobuf.wrappers_pb2 import Int64Value

        event = self.rag_pb2.ChatStreamEvent(
            trace_id=envelope.trace_id,
            sequence=envelope.sequence or 0,
        )
        if _is_int_like(envelope.session_id):
            event.session_id.CopyFrom(Int64Value(value=int(envelope.session_id)))
        if turn_id is not None:
            event.turn_id.CopyFrom(Int64Value(value=turn_id))

        if envelope.type == SseEventType.START:
            event.started.CopyFrom(self.rag_pb2.StreamStarted(message=str(envelope.data.get("message", "started"))))
        elif envelope.type == SseEventType.TOKEN:
            event.token.CopyFrom(
                self.rag_pb2.TokenChunk(
                    text=str(envelope.data.get("text", "")),
                    index=int(envelope.data.get("index", 0)),
                )
            )
        elif envelope.type == SseEventType.CITATION:
            citation = Citation.model_validate(envelope.data)
            event.citation.CopyFrom(self.rag_pb2.CitationChunk(citation=self._citation_to_proto(citation)))
        elif envelope.type == SseEventType.DONE:
            response = ChatResponse.model_validate(envelope.data)
            event.done.CopyFrom(self.rag_pb2.ChatCompleted(response=self._chat_response_to_proto(response)))
        elif envelope.type == SseEventType.ERROR:
            details = [
                self.rag_pb2.FieldViolation(field=str(key), reason=str(value))
                for key, value in (envelope.data.get("details") or {}).items()
            ]
            event.error.CopyFrom(
                self.rag_pb2.StreamError(
                    code=str(envelope.data.get("code", ErrorCode.INTERNAL_ERROR)),
                    message=str(envelope.data.get("message", "stream error")),
                    details=details,
                    retryable=bool(envelope.data.get("retryable", False)),
                )
            )
        return event

    def _chat_response_to_proto(self, response: ChatResponse):
        from google.protobuf.wrappers_pb2 import Int64Value

        proto = self.rag_pb2.ChatResponse(
            answer=response.answer,
            citations=[self._citation_to_proto(item) for item in response.citations],
            token_count=self.rag_pb2.TokenUsage(
                input=response.token_count.input,
                output=response.token_count.output,
            ),
            latency_ms=response.latency_ms,
            model=response.model or "",
            finish_reason=response.finish_reason or "",
            trace_id=response.trace_id or "",
        )
        if response.session_id is not None:
            proto.session_id.CopyFrom(Int64Value(value=response.session_id))
        if response.turn_id is not None:
            proto.turn_id.CopyFrom(Int64Value(value=response.turn_id))
        return proto

    def _citation_to_proto(self, citation: Citation):
        return self.rag_pb2.Citation(
            doc_id=_int_or_zero(citation.doc_id),
            doc_name=citation.doc_name,
            chunk_index=citation.chunk_index,
            text=citation.text,
            score=citation.score,
            page_number=citation.page_number,
        )

    def _session_to_proto(self, session: AgentSession):
        from google.protobuf.timestamp_pb2 import Timestamp

        timestamp = Timestamp()
        timestamp.FromDatetime(session.created_at)
        return self.rag_pb2.AgentSession(
            session_id=_int_or_zero(session.session_id),
            kb_id=_int_or_zero(session.kb_id),
            user_id=_int_or_zero(session.user_id),
            langgraph_state=session.langgraph_state,
            ttl_seconds=session.ttl_seconds,
            created_at=timestamp,
        )


def _context_from_metadata(context: Any) -> RequestContext:
    """从 gRPC 调用元数据构建上下文（兼容 x-corpmind-* 别名）。"""
    metadata = {item.key: item.value for item in context.invocation_metadata()}
    domain_id = metadata.get("x-domain-id") or metadata.get("x-corpmind-domain-id")
    if not domain_id:
        raise ServiceError(
            code=ErrorCode.VALIDATION_ERROR,
            message="missing x-domain-id metadata",
            status_code=400,
            details={"metadata": "x-domain-id"},
        )
    return RequestContext(
        domain_id=domain_id,
        user_id=metadata.get("x-user-id") or metadata.get("x-corpmind-user-id"),
        trace_id=metadata.get("x-trace-id") or metadata.get("x-corpmind-trace-id") or str(uuid4()),
        request_id=metadata.get("x-request-id") or metadata.get("x-corpmind-request-id") or str(uuid4()),
        headers=metadata,
    )


def _grpc_status(grpc_module: Any, code: ErrorCode):
    """平台 ``ErrorCode`` → gRPC ``StatusCode``，供 ``context.abort`` 使用。"""
    mapping = {
        ErrorCode.VALIDATION_ERROR: grpc_module.StatusCode.INVALID_ARGUMENT,
        ErrorCode.UNAUTHORIZED: grpc_module.StatusCode.UNAUTHENTICATED,
        ErrorCode.FORBIDDEN: grpc_module.StatusCode.PERMISSION_DENIED,
        ErrorCode.NOT_FOUND: grpc_module.StatusCode.NOT_FOUND,
        ErrorCode.UPSTREAM_TIMEOUT: grpc_module.StatusCode.DEADLINE_EXCEEDED,
        ErrorCode.UPSTREAM_UNAVAILABLE: grpc_module.StatusCode.UNAVAILABLE,
    }
    return mapping.get(code, grpc_module.StatusCode.INTERNAL)


def _int_or_zero(value: str | int | None) -> int:
    """Proto int64 字段：无法解析时返回 0。"""
    if value is None:
        return 0
    try:
        return int(value)
    except (TypeError, ValueError):
        return 0


def _is_int_like(value: str | int | None) -> bool:
    """判断 session_id 是否可安全转为 int（用于 Proto Int64Value）。"""
    if value is None:
        return False
    try:
        int(value)
    except (TypeError, ValueError):
        return False
    return True

"""Agent Runtime 出站端口（Protocol / ABC）。

定义检索、LLM、会话存储与 SSE 序列化契约，便于 Stub 与 HTTP 实现互换。
"""

from abc import ABC, abstractmethod
from collections.abc import Iterator

from app.contracts.schemas import AgentSession, ChatRequest, Citation, LlmCompletion, LlmStreamChunk, RetrievalResponse, SseEnvelope
from app.core.trace import RequestContext


class RetrievalGateway(ABC):
    """检索服务端口：将用户问题转为带分数的文档块列表。"""

    @abstractmethod
    def search(self, payload: ChatRequest, context: RequestContext) -> RetrievalResponse:
        """根据用户问题与 kb_id 检索相关文档块。

        Args:
            payload: 含 query、top_k、阈值等检索参数。
            context: 租户与用户上下文，用于下游头透传。

        Returns:
            检索结果列表及耗时、告警等元数据。
        """
        raise NotImplementedError


class LlmRouterGateway(ABC):
    """模型路由端口：基于检索上下文生成最终回答。"""

    @abstractmethod
    def complete(
        self,
        payload: ChatRequest,
        citations: list[Citation],
        context: RequestContext,
    ) -> LlmCompletion:
        """基于引用上下文生成最终自然语言答案。

        Args:
            payload: 用户问题及模型相关开关。
            citations: 已由应用层从检索块转换的引用列表。
            context: 链路上下文。

        Returns:
            完整答案、模型名与 token 用量。
        """
        raise NotImplementedError

    @abstractmethod
    def stream_complete(
        self,
        payload: ChatRequest,
        citations: list[Citation],
        context: RequestContext,
    ) -> Iterator[LlmStreamChunk]:
        """基于引用上下文生成真实流式 token 片段。"""
        raise NotImplementedError


class SessionStore(ABC):
    """会话状态仓储：按 ``domain_id`` 隔离键，支持 TTL。"""

    @abstractmethod
    def put(self, session: AgentSession, context: RequestContext) -> None:
        """写入或覆盖会话快照（键含 domain_id）。"""
        raise NotImplementedError

    @abstractmethod
    def get(self, session_id: str, context: RequestContext) -> AgentSession:
        """读取会话；不存在时应抛出 ``ServiceError(NOT_FOUND)``。"""
        raise NotImplementedError

    @abstractmethod
    def delete(self, session_id: str, context: RequestContext) -> None:
        """删除会话；不存在时通常静默成功（实现相关）。"""
        raise NotImplementedError


class SseEventPublisher(ABC):
    """将逻辑事件信封编码为 SSE 字节流片段。"""

    @abstractmethod
    def publish(self, envelope: SseEnvelope) -> bytes:
        """将逻辑信封编码为 SSE 协议字节块（含 event/data 行与空行分隔）。"""
        raise NotImplementedError

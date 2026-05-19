"""LLM Provider 领域端口（多模型供应商抽象）。"""

from abc import ABC, abstractmethod
from collections.abc import Iterator

from app.contracts.schemas import (
    LLMChatStreamChunk,
    LLMChatRequest,
    LLMChatResponse,
    LLMEmbeddingRequest,
    LLMEmbeddingResponse,
    LLMModel,
    RerankRequest,
    RerankResponse,
    RewriteRequest,
    RewriteResponse,
)
from app.core.trace import RequestContext


class LlmProvider(ABC):
    """单个模型供应商适配器。"""

    provider_name: str

    @abstractmethod
    def list_models(self) -> list[LLMModel]:
        """返回该 Provider 暴露的模型列表。"""
        raise NotImplementedError

    @abstractmethod
    def chat(self, payload: LLMChatRequest, context: RequestContext) -> LLMChatResponse:
        """同步对话补全。"""
        raise NotImplementedError

    @abstractmethod
    def stream_chat(self, payload: LLMChatRequest, context: RequestContext) -> Iterator[LLMChatStreamChunk]:
        """流式对话补全。"""
        raise NotImplementedError

    @abstractmethod
    def embeddings(self, payload: LLMEmbeddingRequest, context: RequestContext) -> LLMEmbeddingResponse:
        """向量化。"""
        raise NotImplementedError

    @abstractmethod
    def rewrite(self, payload: RewriteRequest, context: RequestContext) -> RewriteResponse:
        """查询改写。"""
        raise NotImplementedError

    @abstractmethod
    def rerank(self, payload: RerankRequest, context: RequestContext) -> RerankResponse:
        """重排。"""
        raise NotImplementedError

    @abstractmethod
    def health(self) -> str:
        """健康状态字符串（如 ok / degraded）。"""
        raise NotImplementedError

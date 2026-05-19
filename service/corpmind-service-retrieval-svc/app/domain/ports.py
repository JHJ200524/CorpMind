"""Retrieval-Svc 出站端口（检索器与 LLM 增强客户端）。"""

from abc import ABC, abstractmethod

from app.contracts.schemas import RerankResponse, RetrievalChunk, RetrievalRequest, RewriteResponse
from app.core.trace import RequestContext


class VectorRetriever(ABC):
    """向量召回端口。"""

    @abstractmethod
    def search(self, query: str, payload: RetrievalRequest, context: RequestContext) -> list[RetrievalChunk]:
        """按查询向量在指定 kb 集合内检索。"""
        raise NotImplementedError


class KeywordRetriever(ABC):
    """关键词（BM25）召回端口。"""

    @abstractmethod
    def search(self, query: str, payload: RetrievalRequest, context: RequestContext) -> list[RetrievalChunk]:
        """按 BM25 或等价算法检索。"""
        raise NotImplementedError


class QueryRewriteClient(ABC):
    """查询改写客户端（通常委托 LLM-Router）。"""

    @abstractmethod
    def rewrite(self, query: str, conversation_id: str | None, context: RequestContext) -> RewriteResponse:
        """返回改写后的查询文本及元数据。"""
        raise NotImplementedError


class RerankClient(ABC):
    """交叉编码器重排客户端。"""

    @abstractmethod
    def rerank(
        self,
        query: str,
        candidates: list[RetrievalChunk],
        context: RequestContext,
    ) -> RerankResponse:
        """对候选块按 query 相关性重新打分。"""
        raise NotImplementedError

"""检索用例编排（改写 → 召回 → 融合 → 重排 → 截断）。"""

from time import perf_counter

from app.application.rrf import reciprocal_rank_fusion
from app.contracts.schemas import RetrievalRequest, RetrievalResponse
from app.core.config import Settings
from app.core.errors import ServiceError
from app.core.trace import RequestContext
from app.domain.ports import KeywordRetriever, QueryRewriteClient, RerankClient, VectorRetriever


class RetrievalService:
    """Retrieval-Svc 应用服务：编排多路召回与可选增强步骤。"""

    def __init__(
        self,
        *,
        vector_retriever: VectorRetriever,
        keyword_retriever: KeywordRetriever,
        rewrite_client: QueryRewriteClient,
        rerank_client: RerankClient,
        settings: Settings,
    ) -> None:
        """注入检索端口与配置（由 ``dependencies`` 按环境组装）。"""
        self.vector_retriever = vector_retriever
        self.keyword_retriever = keyword_retriever
        self.rewrite_client = rewrite_client
        self.rerank_client = rerank_client
        self.settings = settings

    def search(self, payload: RetrievalRequest, context: RequestContext, *, mode: str) -> RetrievalResponse:
        """执行一次检索流水线。

        Args:
            payload: 检索请求体。
            context: 租户与链路上下文。
            mode: ``hybrid`` / ``vector_only`` / ``keyword_only``（可由路由覆盖）。

        Returns:
            过滤并截断后的 ``RetrievalResponse``。
        """
        started = perf_counter()
        warnings: list[str] = []
        effective_mode = mode
        query = payload.query
        rewritten_query = None
        recall_payload = self._expanded_payload(payload)

        if payload.enable_rewrite:
            try:
                rewrite = self.rewrite_client.rewrite(payload.query, payload.conversation_id, context)
            except ServiceError:
                warnings.append("query rewrite unavailable; using original query")
            else:
                query = rewrite.rewritten_query
                rewritten_query = rewrite.rewritten_query

        if effective_mode == "vector_only":
            results = self.vector_retriever.search(query, recall_payload, context)
            fusion_method = "NONE"
        elif effective_mode == "keyword_only":
            results = self.keyword_retriever.search(query, recall_payload, context)
            fusion_method = "NONE"
        else:
            keyword_results = self.keyword_retriever.search(query, recall_payload, context)
            try:
                vector_results = self.vector_retriever.search(query, recall_payload, context)
            except ServiceError:
                if not self.settings.RETRIEVAL_VECTOR_FALLBACK_ENABLED:
                    raise
                warnings.append("vector retrieval unavailable; downgraded to keyword retrieval")
                results = keyword_results
                fusion_method = "NONE"
            else:
                results = reciprocal_rank_fusion(vector_results, keyword_results)
                fusion_method = "RRF"

        if payload.enable_rerank and results:
            try:
                rerank_results = self.rerank_client.rerank(query, results, context)
            except ServiceError:
                if not self.settings.RETRIEVAL_RERANK_FALLBACK_ENABLED:
                    raise
                warnings.append("rerank unavailable; using retrieval scores")
            else:
                rerank_scores = {item.chunk_id: item.score for item in rerank_results.results}
                for chunk in results:
                    if chunk.chunk_id in rerank_scores:
                        chunk.rerank_score = rerank_scores[chunk.chunk_id]
                        chunk.final_score = chunk.rerank_score
                results.sort(key=lambda item: item.final_score, reverse=True)

        filtered = [chunk for chunk in results if chunk.final_score >= payload.score_threshold][: payload.top_k]
        return RetrievalResponse(
            query=payload.query,
            rewritten_query=rewritten_query,
            results=filtered,
            fusion_method=fusion_method,
            latency_ms=int((perf_counter() - started) * 1000),
            warnings=warnings,
        )

    def readiness(self) -> dict[str, str]:
        """供 ``/ready`` 上报的后端就绪检查项。"""
        checks = {
            "retrieval": "ready",
            "vector_backend": self.settings.RETRIEVAL_VECTOR_BACKEND,
            "keyword_backend": self.settings.RETRIEVAL_KEYWORD_BACKEND,
            "llm_router": "stub" if self.settings.LLM_ROUTER_BASE_URL == "stub" else "configured",
        }
        health = getattr(self.vector_retriever, "health", None)
        checks["vector_store"] = health() if callable(health) else "unknown"
        return checks

    def _expanded_payload(self, payload: RetrievalRequest) -> RetrievalRequest:
        """放大召回 ``top_k``，融合/重排后再按请求 ``top_k`` 截断。"""
        recall_top_k = max(payload.top_k, payload.top_k * self.settings.RETRIEVAL_RECALL_MULTIPLIER)
        return payload.model_copy(update={"top_k": min(recall_top_k, 100)})

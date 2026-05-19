import httpx
from fastapi.testclient import TestClient

from app.application.rrf import reciprocal_rank_fusion
from app.application.service import RetrievalService
from app.contracts.schemas import RerankResponse, RerankResult, RetrievalChunk, RetrievalRequest, RewriteResponse
from app.core.config import Settings
from app.core.errors import ErrorCode, ServiceError
from app.core.trace import RequestContext
from app.infrastructure.clients import HttpLlmRouterRerankClient, HttpLlmRouterRewriteClient
from app.infrastructure.retrievers import InMemoryVectorRetriever, MemoryBm25KeywordRetriever
from app.main import app


def _headers(domain_id: str = "domain-a") -> dict[str, str]:
    return {
        "Authorization": "Bearer internal-dev-token",
        "X-Domain-Id": domain_id,
        "X-Trace-Id": "trace-a",
        "X-Request-Id": "request-a",
    }


def _payload() -> dict[str, object]:
    return {
        "query": "hybrid retrieval knowledge",
        "kb_ids": ["kb-a"],
        "top_k": 5,
        "enable_rewrite": True,
        "enable_rerank": True,
    }


def _context() -> RequestContext:
    return RequestContext(
        domain_id="domain-a",
        user_id="user-a",
        trace_id="trace-a",
        request_id="request-a",
    )


def _settings(**overrides: object) -> Settings:
    defaults = {
        "LLM_ROUTER_BASE_URL": "stub",
        "RETRIEVAL_VECTOR_BACKEND": "memory",
        "RETRIEVAL_KEYWORD_BACKEND": "memory_bm25",
    }
    defaults.update(overrides)
    return Settings(**defaults)


class _NoopRewriteClient:
    def rewrite(self, query: str, conversation_id: str | None, context: RequestContext) -> RewriteResponse:
        return RewriteResponse(
            query=query,
            rewritten_query=query,
            changed=False,
            provider="stub",
            model="stub",
            metadata={"conversation_id": conversation_id, "domain_id": context.domain_id},
        )


class _NoopRerankClient:
    def rerank(self, query: str, candidates: list[RetrievalChunk], context: RequestContext) -> RerankResponse:
        return RerankResponse(
            provider="stub",
            model="stub",
            results=[RerankResult(chunk_id=item.chunk_id, score=item.final_score) for item in candidates],
        )


class _FailingRewriteClient:
    def rewrite(self, query: str, conversation_id: str | None, context: RequestContext) -> RewriteResponse:
        raise ServiceError(
            code=ErrorCode.UPSTREAM_TIMEOUT,
            message="rewrite timeout",
            status_code=504,
            details={"service": "llm-router"},
        )


class _FailingRerankClient:
    def rerank(self, query: str, candidates: list[RetrievalChunk], context: RequestContext) -> RerankResponse:
        raise ServiceError(
            code=ErrorCode.UPSTREAM_UNAVAILABLE,
            message="rerank unavailable",
            status_code=503,
            details={"service": "llm-router"},
        )


class _FailingVectorRetriever:
    def search(self, query: str, payload: RetrievalRequest, context: RequestContext) -> list[RetrievalChunk]:
        raise ServiceError(
            code=ErrorCode.UPSTREAM_UNAVAILABLE,
            message="vector unavailable",
            status_code=503,
            details={"service": "qdrant"},
        )


class _RecordingClient:
    def __init__(self, response: httpx.Response) -> None:
        self.response = response
        self.requests: list[dict[str, object]] = []

    def post(self, path: str, headers: dict[str, str], json: dict[str, object]) -> httpx.Response:
        self.requests.append({"path": path, "headers": headers, "json": json})
        return self.response


def test_search_endpoint_respects_retrieval_type() -> None:
    client = TestClient(app)

    hybrid = client.post("/api/v1/retrieval/search", headers=_headers(), json=_payload() | {"retrieval_type": "hybrid"})
    vector_only = client.post(
        "/api/v1/retrieval/search",
        headers=_headers(),
        json=_payload() | {"retrieval_type": "vector_only", "enable_rerank": False},
    )
    keyword_only = client.post(
        "/api/v1/retrieval/search",
        headers=_headers(),
        json=_payload() | {"retrieval_type": "keyword_only", "enable_rerank": False},
    )

    assert hybrid.status_code == 200
    assert hybrid.json()["fusion_method"] == "RRF"
    assert vector_only.status_code == 200
    assert vector_only.json()["fusion_method"] == "NONE"
    assert keyword_only.status_code == 200
    assert keyword_only.json()["fusion_method"] == "NONE"


def test_keyword_bm25_orders_more_relevant_chunk_first() -> None:
    client = TestClient(app)
    response = client.post(
        "/api/v1/retrieval/keyword-search",
        headers=_headers(),
        json=_payload() | {"query": "handbook enterprise", "enable_rewrite": False, "enable_rerank": False},
    )

    assert response.status_code == 200
    results = response.json()["results"]
    assert results[0]["doc_id"] == "doc-a-1"
    assert results[0]["bm25_score"] >= results[1]["bm25_score"]


def test_domain_filter_prevents_cross_tenant_results() -> None:
    client = TestClient(app)
    response = client.post("/api/v1/retrieval/search", headers=_headers("domain-b"), json=_payload() | {"kb_ids": ["kb-b"]})

    assert response.status_code == 200
    results = response.json()["results"]
    assert len(results) == 1
    assert results[0]["doc_id"] == "doc-b-1"


def test_score_threshold_and_top_k_are_applied() -> None:
    client = TestClient(app)
    response = client.post(
        "/api/v1/retrieval/search",
        headers=_headers(),
        json=_payload() | {"top_k": 1, "score_threshold": 0.4, "enable_rewrite": False},
    )

    assert response.status_code == 200
    results = response.json()["results"]
    assert len(results) == 1
    assert results[0]["final_score"] >= 0.4


def test_missing_domain_header_uses_uniform_error_shape() -> None:
    client = TestClient(app)
    response = client.post(
        "/api/v1/retrieval/search",
        headers={"Authorization": "Bearer internal-dev-token"},
        json=_payload(),
    )

    assert response.status_code == 400
    payload = response.json()
    assert payload["code"] == "VALIDATION_ERROR"
    assert isinstance(payload["details"], dict)


def test_rrf_preserves_scores_for_merged_chunk() -> None:
    vector_results = [
        RetrievalChunk(
            chunk_id="chunk-1",
            doc_id="doc-1",
            doc_name="Doc 1",
            kb_id="kb-a",
            text="alpha beta",
            vector_score=0.9,
            final_score=0.9,
        )
    ]
    keyword_results = [
        RetrievalChunk(
            chunk_id="chunk-1",
            doc_id="doc-1",
            doc_name="Doc 1",
            kb_id="kb-a",
            text="alpha beta",
            bm25_score=0.8,
            final_score=0.8,
        )
    ]

    fused = reciprocal_rank_fusion(vector_results, keyword_results)

    assert len(fused) == 1
    assert fused[0].vector_score == 0.9
    assert fused[0].bm25_score == 0.8
    assert fused[0].fusion_score > 0


def test_rewrite_failure_downgrades_to_original_query_with_warning() -> None:
    service = RetrievalService(
        vector_retriever=InMemoryVectorRetriever(),
        keyword_retriever=MemoryBm25KeywordRetriever(),
        rewrite_client=_FailingRewriteClient(),
        rerank_client=_NoopRerankClient(),
        settings=_settings(),
    )

    response = service.search(
        RetrievalRequest(query="hybrid retrieval", kb_ids=["kb-a"], top_k=5, enable_rewrite=True, enable_rerank=False),
        _context(),
        mode="hybrid",
    )

    assert response.warnings == ["query rewrite unavailable; using original query"]
    assert response.query == "hybrid retrieval"
    assert response.rewritten_query is None


def test_rerank_failure_keeps_retrieval_scores_with_warning() -> None:
    service = RetrievalService(
        vector_retriever=InMemoryVectorRetriever(),
        keyword_retriever=MemoryBm25KeywordRetriever(),
        rewrite_client=_NoopRewriteClient(),
        rerank_client=_FailingRerankClient(),
        settings=_settings(RETRIEVAL_RERANK_FALLBACK_ENABLED=True),
    )

    response = service.search(
        RetrievalRequest(query="hybrid retrieval", kb_ids=["kb-a"], top_k=5, enable_rewrite=False, enable_rerank=True),
        _context(),
        mode="hybrid",
    )

    assert "rerank unavailable; using retrieval scores" in response.warnings
    assert response.results[0].final_score > 0


def test_hybrid_vector_failure_downgrades_to_keyword_results() -> None:
    service = RetrievalService(
        vector_retriever=_FailingVectorRetriever(),
        keyword_retriever=MemoryBm25KeywordRetriever(),
        rewrite_client=_NoopRewriteClient(),
        rerank_client=_NoopRerankClient(),
        settings=_settings(RETRIEVAL_VECTOR_FALLBACK_ENABLED=True),
    )

    response = service.search(
        RetrievalRequest(query="retrieval keyword", kb_ids=["kb-a"], top_k=5, enable_rewrite=False, enable_rerank=False),
        _context(),
        mode="hybrid",
    )

    assert response.fusion_method == "NONE"
    assert "vector retrieval unavailable; downgraded to keyword retrieval" in response.warnings
    assert response.results


def test_vector_only_failure_returns_structured_error() -> None:
    service = RetrievalService(
        vector_retriever=_FailingVectorRetriever(),
        keyword_retriever=MemoryBm25KeywordRetriever(),
        rewrite_client=_NoopRewriteClient(),
        rerank_client=_NoopRerankClient(),
        settings=_settings(),
    )

    try:
        service.search(
            RetrievalRequest(query="retrieval keyword", kb_ids=["kb-a"], top_k=5, enable_rewrite=False, enable_rerank=False),
            _context(),
            mode="vector_only",
        )
    except ServiceError as exc:
        assert exc.code == ErrorCode.UPSTREAM_UNAVAILABLE
    else:
        raise AssertionError("expected ServiceError")


def test_http_rewrite_client_maps_request_headers_and_body() -> None:
    response = httpx.Response(
        200,
        json={
            "query": "hello",
            "rewritten_query": "hello?",
            "changed": True,
            "provider": "openai",
            "model": "gpt-4o-mini",
            "metadata": {},
        },
    )
    client = _RecordingClient(response)
    rewrite_client = HttpLlmRouterRewriteClient(
        base_url="http://llm-router",
        timeout_seconds=5.0,
        internal_api_token="internal-dev-token",
        http_client=client,
    )

    result = rewrite_client.rewrite("hello", "conv-1", _context())

    assert result.rewritten_query == "hello?"
    assert client.requests[0]["path"] == "/api/v1/llm/rewrite"
    assert client.requests[0]["headers"]["X-Domain-Id"] == "domain-a"
    assert client.requests[0]["json"]["conversation_id"] == "conv-1"


def test_http_rerank_client_maps_candidates() -> None:
    response = httpx.Response(
        200,
        json={
            "provider": "deepseek",
            "model": "deepseek-chat",
            "results": [{"chunk_id": "chunk-1", "score": 0.8}],
        },
    )
    client = _RecordingClient(response)
    rerank_client = HttpLlmRouterRerankClient(
        base_url="http://llm-router",
        timeout_seconds=5.0,
        internal_api_token="internal-dev-token",
        http_client=client,
    )

    result = rerank_client.rerank(
        "hello",
        [
            RetrievalChunk(
                chunk_id="chunk-1",
                doc_id="doc-1",
                doc_name="Doc 1",
                kb_id="kb-a",
                text="hello world",
            )
        ],
        _context(),
    )

    assert result.results[0].chunk_id == "chunk-1"
    assert client.requests[0]["path"] == "/api/v1/llm/rerank"
    assert client.requests[0]["json"]["candidates"][0]["text"] == "hello world"

"""查询改写与重排客户端：Stub 与 LLM-Router HTTP。"""

from __future__ import annotations

from typing import Any

import httpx

from app.contracts.schemas import RerankResponse, RerankResult, RetrievalChunk, RewriteResponse
from app.core.config import Settings
from app.core.errors import ErrorCode, ServiceError
from app.core.trace import RequestContext
from app.domain.ports import QueryRewriteClient, RerankClient


def _normalize(text: str) -> str:
    normalized = " ".join(text.split())
    return normalized.rstrip("?") + "?"


def _score(query: str, candidate: str) -> float:
    query_terms = {term.lower() for term in query.split()}
    candidate_terms = {term.lower() for term in candidate.split()}
    if not query_terms:
        return 0.0
    return round(len(query_terms & candidate_terms) / len(query_terms), 4)


def _downstream_headers(internal_api_token: str, context: RequestContext) -> dict[str, str]:
    headers = {
        "Authorization": f"Bearer {internal_api_token}",
        "X-Domain-Id": context.domain_id,
        "X-Trace-Id": context.trace_id,
        "X-Request-Id": context.request_id,
    }
    if context.user_id:
        headers["X-User-Id"] = context.user_id
    return headers


class StubRewriteClient(QueryRewriteClient):
    """本地确定性改写（规范化问号等）。"""

    def rewrite(self, query: str, conversation_id: str | None, context: RequestContext) -> RewriteResponse:
        """返回规范化后的查询，不调用外部模型。"""
        rewritten = _normalize(query)
        return RewriteResponse(
            query=query,
            rewritten_query=rewritten,
            changed=rewritten != query,
            provider="openai",
            model="gpt-4o-mini",
            metadata={"conversation_id": conversation_id, "domain_id": context.domain_id},
        )


class StubRerankClient(RerankClient):
    """基于词重叠的假重排。"""

    def rerank(
        self,
        query: str,
        candidates: list[RetrievalChunk],
        context: RequestContext,
    ) -> RerankResponse:
        ranked = sorted(
            (RerankResult(chunk_id=item.chunk_id, score=_score(query, item.text)) for item in candidates),
            key=lambda item: item.score,
            reverse=True,
        )
        return RerankResponse(provider="deepseek", model="deepseek-chat", results=ranked)


class HttpLlmRouterRewriteClient(QueryRewriteClient):
    def __init__(
        self,
        *,
        base_url: str,
        timeout_seconds: float,
        internal_api_token: str,
        http_client: httpx.Client | None = None,
    ) -> None:
        self.internal_api_token = internal_api_token
        self._client = http_client or httpx.Client(base_url=base_url.rstrip("/"), timeout=timeout_seconds)

    def rewrite(self, query: str, conversation_id: str | None, context: RequestContext) -> RewriteResponse:
        response = self._post(
            "/api/v1/llm/rewrite",
            headers=_downstream_headers(self.internal_api_token, context),
            json={"query": query, "conversation_id": conversation_id, "metadata": {"domain_id": context.domain_id}},
        )
        try:
            return RewriteResponse.model_validate(response.json())
        except Exception as exc:
            raise ServiceError(
                code=ErrorCode.UPSTREAM_UNAVAILABLE,
                message="llm-router rewrite returned an invalid response",
                status_code=503,
                details={"service": "llm-router", "endpoint": "/api/v1/llm/rewrite", "error": str(exc)},
            ) from exc

    def _post(self, path: str, *, headers: dict[str, str], json: dict[str, Any]) -> httpx.Response:
        return _http_post(self._client, path=path, headers=headers, json=json, service_name="llm-router")


class HttpLlmRouterRerankClient(RerankClient):
    def __init__(
        self,
        *,
        base_url: str,
        timeout_seconds: float,
        internal_api_token: str,
        http_client: httpx.Client | None = None,
    ) -> None:
        self.internal_api_token = internal_api_token
        self._client = http_client or httpx.Client(base_url=base_url.rstrip("/"), timeout=timeout_seconds)

    def rerank(
        self,
        query: str,
        candidates: list[RetrievalChunk],
        context: RequestContext,
    ) -> RerankResponse:
        response = self._post(
            "/api/v1/llm/rerank",
            headers=_downstream_headers(self.internal_api_token, context),
            json={
                "query": query,
                "candidates": [
                    {"chunk_id": item.chunk_id, "text": item.text, "metadata": item.metadata}
                    for item in candidates
                ],
            },
        )
        try:
            return RerankResponse.model_validate(response.json())
        except Exception as exc:
            raise ServiceError(
                code=ErrorCode.UPSTREAM_UNAVAILABLE,
                message="llm-router rerank returned an invalid response",
                status_code=503,
                details={"service": "llm-router", "endpoint": "/api/v1/llm/rerank", "error": str(exc)},
            ) from exc

    def _post(self, path: str, *, headers: dict[str, str], json: dict[str, Any]) -> httpx.Response:
        return _http_post(self._client, path=path, headers=headers, json=json, service_name="llm-router")


def _http_post(
    client: httpx.Client,
    *,
    path: str,
    headers: dict[str, str],
    json: dict[str, Any],
    service_name: str,
) -> httpx.Response:
    try:
        response = client.post(path, headers=headers, json=json)
    except httpx.TimeoutException as exc:
        raise ServiceError(
            code=ErrorCode.UPSTREAM_TIMEOUT,
            message=f"{service_name} request timed out",
            status_code=504,
            details={"service": service_name, "endpoint": path},
        ) from exc
    except httpx.HTTPError as exc:
        raise ServiceError(
            code=ErrorCode.UPSTREAM_UNAVAILABLE,
            message=f"{service_name} is unavailable",
            status_code=503,
            details={"service": service_name, "endpoint": path, "error": str(exc)},
        ) from exc

    if response.status_code >= 400:
        error_code = ErrorCode.UPSTREAM_TIMEOUT if response.status_code == 408 else ErrorCode.UPSTREAM_UNAVAILABLE
        status_code = 504 if response.status_code == 408 else 503
        message = (
            f"{service_name} request timed out" if response.status_code == 408 else f"{service_name} returned HTTP {response.status_code}"
        )
        raise ServiceError(
            code=error_code,
            message=message,
            status_code=status_code,
            details={"service": service_name, "endpoint": path, "status_code": response.status_code},
        )
    return response


def build_rewrite_client(settings: Settings) -> QueryRewriteClient:
    """``LLM_ROUTER_BASE_URL=stub`` 时返回 Stub，否则 HTTP 客户端。"""
    if settings.LLM_ROUTER_BASE_URL == "stub":
        return StubRewriteClient()
    return HttpLlmRouterRewriteClient(
        base_url=settings.LLM_ROUTER_BASE_URL,
        timeout_seconds=settings.LLM_ROUTER_TIMEOUT_SECONDS,
        internal_api_token=settings.INTERNAL_API_TOKEN,
    )


def build_rerank_client(settings: Settings) -> RerankClient:
    """``LLM_ROUTER_BASE_URL=stub`` 时返回 Stub，否则 HTTP 客户端。"""
    if settings.LLM_ROUTER_BASE_URL == "stub":
        return StubRerankClient()
    return HttpLlmRouterRerankClient(
        base_url=settings.LLM_ROUTER_BASE_URL,
        timeout_seconds=settings.LLM_ROUTER_TIMEOUT_SECONDS,
        internal_api_token=settings.INTERNAL_API_TOKEN,
    )

from __future__ import annotations

from typing import Any

import httpx

from app.contracts.schemas import ChatRequest, Citation, LlmCompletion, RetrievalChunk, RetrievalResponse, TokenUsage
from app.core.errors import ErrorCode, ServiceError
from app.core.trace import RequestContext
from app.domain.ports import LlmRouterGateway, RetrievalGateway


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


class StubRetrievalGateway(RetrievalGateway):
    def search(self, payload: ChatRequest, context: RequestContext) -> RetrievalResponse:
        return RetrievalResponse(
            query=payload.query,
            rewritten_query=payload.query.strip(),
            results=[
                RetrievalChunk(
                    chunk_id="chunk-1",
                    doc_id="doc-1",
                    doc_name="CorpMind Handbook",
                    kb_id=str(payload.kb_id),
                    text=f"Knowledge for {context.domain_id} about {payload.query}",
                    page_number=1,
                    chunk_index=0,
                    final_score=0.91,
                )
            ],
            fusion_method="RRF",
            latency_ms=12,
        )


class StubLlmRouterGateway(LlmRouterGateway):
    def complete(
        self,
        payload: ChatRequest,
        citations: list[Citation],
        context: RequestContext,
    ) -> LlmCompletion:
        answer = f"{payload.query} | domain={context.domain_id} | citations={len(citations)}"
        return LlmCompletion(
            answer=answer,
            provider="openai",
            model="gpt-4o-mini",
            finish_reason="stop",
            usage=TokenUsage(
                input=max(1, len(payload.query) // 4),
                output=max(1, len(answer) // 6),
            ),
        )


class HttpRetrievalGateway(RetrievalGateway):
    def __init__(
        self,
        *,
        base_url: str,
        timeout_seconds: float,
        internal_api_token: str,
        http_client: httpx.Client | None = None,
    ) -> None:
        self.base_url = base_url.rstrip("/")
        self.internal_api_token = internal_api_token
        self._client = http_client or httpx.Client(base_url=self.base_url, timeout=timeout_seconds)

    def search(self, payload: ChatRequest, context: RequestContext) -> RetrievalResponse:
        body = {
            "query": payload.query,
            "kb_ids": [str(payload.kb_id)],
            "top_k": payload.top_k,
            "retrieval_type": "hybrid",
            "filters": payload.metadata,
            "enable_rewrite": payload.enable_rewrite,
            "enable_rerank": payload.enable_rerank,
            "score_threshold": payload.retrieval_threshold,
            "conversation_id": payload.conversation_id or _normalize_session_id(payload.session_id),
        }
        response = self._post(
            "/api/v1/retrieval/search",
            headers=_downstream_headers(self.internal_api_token, context),
            json=body,
            service_name="retrieval-svc",
        )
        try:
            return RetrievalResponse.model_validate(response.json())
        except Exception as exc:
            raise ServiceError(
                code=ErrorCode.UPSTREAM_UNAVAILABLE,
                message="retrieval-svc returned an invalid response",
                status_code=503,
                details={"service": "retrieval-svc", "endpoint": "/api/v1/retrieval/search", "error": str(exc)},
            ) from exc

    def _post(self, path: str, *, headers: dict[str, str], json: dict[str, Any], service_name: str) -> httpx.Response:
        try:
            response = self._client.post(path, headers=headers, json=json)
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
            message = f"{service_name} returned HTTP {response.status_code}"
            error_code = ErrorCode.UPSTREAM_UNAVAILABLE
            status_code = 503
            if response.status_code == 408:
                message = f"{service_name} request timed out"
                error_code = ErrorCode.UPSTREAM_TIMEOUT
                status_code = 504
            raise ServiceError(
                code=error_code,
                message=message,
                status_code=status_code,
                details={"service": service_name, "endpoint": path, "status_code": response.status_code},
            )
        return response


class HttpLlmRouterGateway(LlmRouterGateway):
    def __init__(
        self,
        *,
        base_url: str,
        timeout_seconds: float,
        internal_api_token: str,
        model: str,
        http_client: httpx.Client | None = None,
    ) -> None:
        self.base_url = base_url.rstrip("/")
        self.internal_api_token = internal_api_token
        self.model = model
        self._client = http_client or httpx.Client(base_url=self.base_url, timeout=timeout_seconds)

    def complete(
        self,
        payload: ChatRequest,
        citations: list[Citation],
        context: RequestContext,
    ) -> LlmCompletion:
        body = {
            "model": self.model,
            "messages": [
                {
                    "role": "system",
                    "content": (
                        "You are the CorpMind agent runtime. Answer the user with the supplied enterprise "
                        "knowledge context. If context is insufficient, say what is missing."
                    ),
                },
                {"role": "user", "content": self._user_prompt(payload, citations)},
            ],
            "temperature": 0.2,
            "max_tokens": 2048,
            "top_p": 1.0,
            "stream": False,
        }
        response = self._post(
            "/api/v1/llm/chat/completions",
            headers=_downstream_headers(self.internal_api_token, context),
            json=body,
        )
        try:
            payload_json = response.json()
            choice = payload_json["choices"][0]
            usage = payload_json.get("usage", {})
            return LlmCompletion(
                answer=choice["message"]["content"],
                provider=payload_json.get("provider"),
                model=payload_json.get("model", self.model),
                finish_reason=choice.get("finish_reason", "stop"),
                usage=TokenUsage(
                    input=int(usage.get("prompt_tokens", 0)),
                    output=int(usage.get("completion_tokens", 0)),
                ),
            )
        except Exception as exc:
            raise ServiceError(
                code=ErrorCode.UPSTREAM_UNAVAILABLE,
                message="llm-router returned an invalid response",
                status_code=503,
                details={"service": "llm-router", "endpoint": "/api/v1/llm/chat/completions", "error": str(exc)},
            ) from exc

    def _post(self, path: str, *, headers: dict[str, str], json: dict[str, Any]) -> httpx.Response:
        try:
            response = self._client.post(path, headers=headers, json=json)
        except httpx.TimeoutException as exc:
            raise ServiceError(
                code=ErrorCode.UPSTREAM_TIMEOUT,
                message="llm-router request timed out",
                status_code=504,
                details={"service": "llm-router", "endpoint": path},
            ) from exc
        except httpx.HTTPError as exc:
            raise ServiceError(
                code=ErrorCode.UPSTREAM_UNAVAILABLE,
                message="llm-router is unavailable",
                status_code=503,
                details={"service": "llm-router", "endpoint": path, "error": str(exc)},
            ) from exc

        if response.status_code >= 400:
            message = "llm-router returned an upstream error"
            error_code = ErrorCode.UPSTREAM_UNAVAILABLE
            status_code = 503
            if response.status_code == 408:
                message = "llm-router request timed out"
                error_code = ErrorCode.UPSTREAM_TIMEOUT
                status_code = 504
            raise ServiceError(
                code=error_code,
                message=message,
                status_code=status_code,
                details={"service": "llm-router", "endpoint": path, "status_code": response.status_code},
            )
        return response

    def _user_prompt(self, payload: ChatRequest, citations: list[Citation]) -> str:
        context_lines = []
        for index, citation in enumerate(citations, start=1):
            context_lines.append(f"[{index}] {citation.doc_name} p.{citation.page_number} {citation.text}")
        context_block = "\n".join(context_lines) if context_lines else "(no retrieval context)"
        return f"Question:\n{payload.query}\n\nContext:\n{context_block}"


def _normalize_session_id(session_id: str | int | None) -> str | None:
    if session_id is None:
        return None
    return str(session_id)

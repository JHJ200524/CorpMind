"""下游服务适配器：Retrieval-Svc、LLM-Router 的 HTTP 与 Stub 实现。

Stub 用于本地/MVP；HTTP 实现统一透传 ``X-Domain-Id`` / Trace 头与内部 Token，
并将超时与 5xx 映射为 ``ServiceError``（``UPSTREAM_*``）。
"""

from __future__ import annotations

import json
from typing import Any

import httpx

from app.contracts.schemas import ChatRequest, Citation, LlmCompletion, LlmStreamChunk, RetrievalChunk, RetrievalResponse, TokenUsage
from app.core.errors import ErrorCode, ServiceError
from app.core.trace import RequestContext
from app.domain.ports import LlmRouterGateway, RetrievalGateway


def _downstream_headers(internal_api_token: str, context: RequestContext) -> dict[str, str]:
    """构造调用 Python/Java 数据面时的标准内网请求头。"""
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
    """确定性假数据检索，不发起网络调用。"""

    def search(self, payload: ChatRequest, context: RequestContext) -> RetrievalResponse:
        """返回固定单条 chunk，便于本地与 CI 不依赖 Retrieval-Svc。"""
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
    """确定性假数据补全，用于联调前冒烟。"""

    def complete(
        self,
        payload: ChatRequest,
        citations: list[Citation],
        context: RequestContext,
    ) -> LlmCompletion:
        """拼接 query/domain/引用数作为假答案，并估算 token 用量。"""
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

    def stream_complete(
        self,
        payload: ChatRequest,
        citations: list[Citation],
        context: RequestContext,
    ):
        """将完整答案按词切分为假 token 流。"""
        result = self.complete(payload, citations, context)
        for token in result.answer.split(" "):
            yield LlmStreamChunk(text=token + " ", provider=result.provider, model=result.model)
        yield LlmStreamChunk(
            provider=result.provider,
            model=result.model,
            finish_reason=result.finish_reason,
            usage=result.usage,
        )


class HttpRetrievalGateway(RetrievalGateway):
    """通过 HTTP 调用 Retrieval-Svc ``/api/v1/retrieval/search``。"""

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
        # 可注入 Client 便于单测 mock 传输层
        self._client = http_client or httpx.Client(base_url=self.base_url, timeout=timeout_seconds)

    def search(self, payload: ChatRequest, context: RequestContext) -> RetrievalResponse:
        """POST Retrieval-Svc 搜索接口并校验响应为 ``RetrievalResponse``。"""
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
        """统一 POST：网络异常与 HTTP 4xx/5xx 映射为 ``ServiceError``。"""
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
            # 408 单独映射为 UPSTREAM_TIMEOUT，其余 4xx/5xx 视为不可用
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
    """通过 HTTP 调用 LLM-Router ``/api/v1/llm/chat/completions``。"""

    def __init__(
        self,
        *,
        base_url: str,
        timeout_seconds: float,
        internal_api_token: str,
        model: str,
        stream_timeout_seconds: float | None = None,
        http_client: httpx.Client | None = None,
    ) -> None:
        self.base_url = base_url.rstrip("/")
        self.internal_api_token = internal_api_token
        self.model = model
        self.stream_timeout_seconds = stream_timeout_seconds or timeout_seconds
        self._client = http_client or httpx.Client(base_url=self.base_url, timeout=timeout_seconds)

    def complete(
        self,
        payload: ChatRequest,
        citations: list[Citation],
        context: RequestContext,
    ) -> LlmCompletion:
        """构造 OpenAI 风格 chat/completions 请求并解析 choices[0]。"""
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

    def stream_complete(
            self,
            payload: ChatRequest,
            citations: list[Citation],
            context: RequestContext,
    ):
        """
        调用 LLM-Router 流式聊天接口，
        持续消费 SSE 响应并产出 LlmStreamChunk。
        """

        # 构建下游 LLM 请求体
        body = {
            "model": self.model,
            "messages": [
                {
                    "role": "system",
                    "content": (
                        "You are the CorpMind agent runtime. "
                        "Answer the user with the supplied enterprise "
                        "knowledge context. If context is insufficient, "
                        "say what is missing."
                    ),
                },
                {
                    "role": "user",
                    "content": self._user_prompt(payload, citations),
                },
            ],
            "temperature": 0.2,
            "max_tokens": 2048,
            "top_p": 1.0,
            "stream": True,
        }

        try:
            # 建立 SSE 流式连接
            with self._client.stream(
                    "POST",
                    "/api/v1/llm/chat/completions",
                    headers=_downstream_headers(
                        self.internal_api_token,
                        context,
                    ),
                    json=body,
                    timeout=self.stream_timeout_seconds,
            ) as response:

                # HTTP 状态码异常
                if response.status_code >= 400:
                    raise _http_status_error(
                        "llm-router",
                        "/api/v1/llm/chat/completions",
                        response.status_code,
                    )

                # 逐行消费 SSE 数据
                for line in response.iter_lines():

                    # 解析 SSE data 字段
                    event = _parse_sse_data(line)
                    if event is None:
                        continue

                    # 流结束标记
                    if event == "[DONE]":
                        break

                    # 解析 JSON chunk
                    chunk = _json_object(event)

                    # 下游返回业务错误
                    if "error" in chunk:
                        error = chunk.get("error") or {}

                        raise ServiceError(
                            code=ErrorCode.UPSTREAM_UNAVAILABLE,
                            message=str(
                                error.get("message")
                                or "llm-router stream returned an error"
                            ),
                            status_code=503,
                            details={
                                "service": "llm-router",
                                "endpoint": "/api/v1/llm/chat/completions",
                                "error": error,
                            },
                        )

                    provider = chunk.get("provider")
                    model = chunk.get("model", self.model)

                    # 遍历 choices 增量内容
                    for choice in chunk.get("choices", []):

                        if not isinstance(choice, dict):
                            continue

                        # 增量 delta 数据
                        delta = choice.get("delta") or {}
                        if not isinstance(delta, dict):
                            delta = {}

                        content = delta.get("content") or ""

                        # 流结束原因
                        finish_reason = choice.get("finish_reason")

                        # Token 使用统计
                        usage_payload = chunk.get("usage")
                        usage = None

                        if isinstance(usage_payload, dict):
                            usage = TokenUsage(
                                input=int(
                                    usage_payload.get("prompt_tokens", 0)
                                ),
                                output=int(
                                    usage_payload.get("completion_tokens", 0)
                                ),
                            )

                        # 仅在存在有效内容时向上游输出 chunk
                        if content or finish_reason or usage:
                            yield LlmStreamChunk(
                                text=str(content),
                                provider=str(provider)
                                if provider else None,
                                model=str(model)
                                if model else None,
                                finish_reason=str(finish_reason)
                                if finish_reason else None,
                                usage=usage,
                            )

        # 业务异常直接透传
        except ServiceError:
            raise

        # 下游超时
        except httpx.TimeoutException as exc:
            raise ServiceError(
                code=ErrorCode.UPSTREAM_TIMEOUT,
                message="llm-router stream timed out",
                status_code=504,
                details={
                    "service": "llm-router",
                    "endpoint": "/api/v1/llm/chat/completions",
                },
            ) from exc

        # HTTP/网络异常
        except httpx.HTTPError as exc:
            raise ServiceError(
                code=ErrorCode.UPSTREAM_UNAVAILABLE,
                message="llm-router stream is unavailable",
                status_code=503,
                details={
                    "service": "llm-router",
                    "endpoint": "/api/v1/llm/chat/completions",
                    "error": str(exc),
                },
            ) from exc

    def _post(self, path: str, *, headers: dict[str, str], json: dict[str, Any]) -> httpx.Response:
        """LLM-Router 专用 POST 封装（错误语义与 Retrieval 侧一致）。"""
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
        """将引用格式化为带序号的 Context 块，拼入 user 消息。"""
        context_lines = []
        for index, citation in enumerate(citations, start=1):
            context_lines.append(f"[{index}] {citation.doc_name} p.{citation.page_number} {citation.text}")
        context_block = "\n".join(context_lines) if context_lines else "(no retrieval context)"
        return f"Question:\n{payload.query}\n\nContext:\n{context_block}"


def _normalize_session_id(session_id: str | int | None) -> str | None:
    """检索请求体中的 conversation_id 回退：统一为字符串或 None。"""
    if session_id is None:
        return None
    return str(session_id)


def _parse_sse_data(line: str | bytes) -> str | None:
    """从 SSE 行提取 ``data:`` 载荷；非 data 行返回 None。"""
    text = line.decode("utf-8") if isinstance(line, bytes) else line
    text = text.strip()
    if not text or text.startswith(":") or not text.startswith("data:"):
        return None
    return text.removeprefix("data:").strip()


def _json_object(raw: str) -> dict[str, Any]:
    """解析流式 JSON 块；非法时抛 ``ServiceError``。"""
    try:
        payload = json.loads(raw)
    except json.JSONDecodeError as exc:
        raise ServiceError(
            code=ErrorCode.UPSTREAM_UNAVAILABLE,
            message="llm-router returned an invalid stream chunk",
            status_code=503,
            details={"service": "llm-router", "endpoint": "/api/v1/llm/chat/completions", "error": str(exc)},
        ) from exc
    if not isinstance(payload, dict):
        raise ServiceError(
            code=ErrorCode.UPSTREAM_UNAVAILABLE,
            message="llm-router returned an invalid stream chunk",
            status_code=503,
            details={
                "service": "llm-router",
                "endpoint": "/api/v1/llm/chat/completions",
                "chunk_type": type(payload).__name__,
            },
        )
    return payload


def _http_status_error(service_name: str, endpoint: str, status_code: int) -> ServiceError:
    """将 HTTP 状态码映射为 ``ServiceError``（含 429 限流）。"""
    if status_code == 408:
        return ServiceError(
            code=ErrorCode.UPSTREAM_TIMEOUT,
            message=f"{service_name} request timed out",
            status_code=504,
            details={"service": service_name, "endpoint": endpoint, "status_code": status_code},
        )
    if status_code == 429:
        return ServiceError(
            code=ErrorCode.RATE_LIMITED,
            message=f"{service_name} rate limit exceeded",
            status_code=429,
            details={"service": service_name, "endpoint": endpoint, "status_code": status_code},
        )
    return ServiceError(
        code=ErrorCode.UPSTREAM_UNAVAILABLE,
        message=f"{service_name} returned HTTP {status_code}",
        status_code=503,
        details={"service": service_name, "endpoint": endpoint, "status_code": status_code},
    )

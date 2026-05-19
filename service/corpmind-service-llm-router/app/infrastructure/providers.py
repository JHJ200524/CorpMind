"""Provider 实现：确定性 Mock、OpenAI/Ollama/DeepSeek HTTP 适配与注册表。"""

from __future__ import annotations

import hashlib
import json
import math
from abc import ABC
from collections.abc import Iterator
from uuid import uuid4

import httpx

from app.contracts.schemas import (
    ChatChoice,
    ChatChoiceMessage,
    EmbeddingItem,
    LLMChatRequest,
    LLMChatResponse,
    LLMChatStreamChunk,
    LLMEmbeddingRequest,
    LLMEmbeddingResponse,
    LLMModel,
    LLMStreamChoice,
    LLMStreamChoiceDelta,
    RerankRequest,
    RerankResponse,
    RerankResult,
    RewriteRequest,
    RewriteResponse,
    Usage,
)
from app.core.config import Settings
from app.core.errors import ErrorCode, ServiceError
from app.core.trace import RequestContext
from app.domain.providers import LlmProvider


def _token_usage(text: str) -> Usage:
    prompt_tokens = max(1, math.ceil(len(text) / 4))
    completion_tokens = max(1, math.ceil(len(text) / 6))
    return Usage(
        prompt_tokens=prompt_tokens,
        completion_tokens=completion_tokens,
        total_tokens=prompt_tokens + completion_tokens,
    )


def _embedding_for_text(text: str, length: int = 6) -> list[float]:
    digest = hashlib.sha256(text.encode("utf-8")).digest()
    return [round((digest[index] / 255.0), 6) for index in range(length)]


def _normalize_query(query: str) -> str:
    normalized = " ".join(query.split())
    return normalized.rstrip("?") + "?"


def _overlap_score(query: str, candidate: str) -> float:
    query_terms = {term.lower() for term in query.split()}
    candidate_terms = {term.lower() for term in candidate.split()}
    if not query_terms:
        return 0.0
    return round(len(query_terms & candidate_terms) / len(query_terms), 4)


def _safe_json_loads(raw: str) -> dict[str, object]:
    try:
        payload = json.loads(raw)
    except json.JSONDecodeError as exc:
        raise ServiceError(
            code=ErrorCode.UPSTREAM_UNAVAILABLE,
            message="provider returned an invalid streaming chunk",
            status_code=503,
            details={"error": str(exc)},
        ) from exc
    if not isinstance(payload, dict):
        raise ServiceError(
            code=ErrorCode.UPSTREAM_UNAVAILABLE,
            message="provider returned an invalid streaming chunk",
            status_code=503,
            details={"chunk_type": type(payload).__name__},
        )
    return payload


def _map_http_error(service_name: str, endpoint: str, status_code: int) -> ServiceError:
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


class DeterministicProvider(LlmProvider, ABC):
    def __init__(self, provider_name: str, chat_model: str, embedding_model: str) -> None:
        self.provider_name = provider_name
        self.chat_model = chat_model
        self.embedding_model = embedding_model

    def list_models(self) -> list[LLMModel]:
        return [
            LLMModel(
                id=self.chat_model,
                provider=self.provider_name,
                type="chat",
                max_tokens=8192,
                available=True,
                description=f"{self.provider_name} deterministic chat model",
            ),
            LLMModel(
                id=self.embedding_model,
                provider=self.provider_name,
                type="embedding",
                max_tokens=4096,
                available=True,
                description=f"{self.provider_name} deterministic embedding model",
            ),
        ]

    def chat(self, payload: LLMChatRequest, context: RequestContext) -> LLMChatResponse:
        user_messages = [message.content for message in payload.messages if message.role == "user"]
        content = user_messages[-1] if user_messages else ""
        answer = f"[{self.provider_name}|{context.domain_id}] {content}"
        return LLMChatResponse(
            model=payload.model,
            provider=self.provider_name,
            choices=[
                ChatChoice(
                    index=0,
                    message=ChatChoiceMessage(content=answer),
                )
            ],
            usage=_token_usage(content),
        )

    def stream_chat(self, payload: LLMChatRequest, context: RequestContext) -> Iterator[LLMChatStreamChunk]:
        response = self.chat(payload, context)
        stream_id = f"chatcmpl-{uuid4()}"
        yield LLMChatStreamChunk(
            id=stream_id,
            model=response.model,
            provider=response.provider,
            choices=[LLMStreamChoice(delta=LLMStreamChoiceDelta(role="assistant"))],
        )
        content = response.choices[0].message.content
        for token in content.split(" "):
            yield LLMChatStreamChunk(
                id=stream_id,
                model=response.model,
                provider=response.provider,
                choices=[LLMStreamChoice(delta=LLMStreamChoiceDelta(content=token + " "))],
            )
        yield LLMChatStreamChunk(
            id=stream_id,
            model=response.model,
            provider=response.provider,
            choices=[LLMStreamChoice(delta=LLMStreamChoiceDelta(), finish_reason="stop")],
            usage=response.usage,
        )

    def embeddings(self, payload: LLMEmbeddingRequest, _context: RequestContext) -> LLMEmbeddingResponse:
        inputs = [payload.input] if isinstance(payload.input, str) else payload.input
        data = [
            EmbeddingItem(index=index, embedding=_embedding_for_text(text), text=text)
            for index, text in enumerate(inputs)
        ]
        prompt_tokens = sum(max(1, len(text) // 4) for text in inputs)
        return LLMEmbeddingResponse(
            model=payload.model,
            data=data,
            usage={"prompt_tokens": prompt_tokens, "total_tokens": prompt_tokens},
        )

    def rewrite(self, payload: RewriteRequest, _context: RequestContext) -> RewriteResponse:
        rewritten = _normalize_query(payload.query)
        return RewriteResponse(
            query=payload.query,
            rewritten_query=rewritten,
            changed=rewritten != payload.query,
            provider=self.provider_name,
            model=self.chat_model,
            metadata={"strategy": "normalize_whitespace"},
        )

    def rerank(self, payload: RerankRequest, _context: RequestContext) -> RerankResponse:
        ranked = sorted(
            (
                RerankResult(chunk_id=item.chunk_id, score=_overlap_score(payload.query, item.text))
                for item in payload.candidates
            ),
            key=lambda item: item.score,
            reverse=True,
        )
        return RerankResponse(provider=self.provider_name, model=self.chat_model, results=ranked)

    def health(self) -> str:
        return "mock"


class OpenAICompatibleProvider(LlmProvider):
    def __init__(
        self,
        *,
        provider_name: str,
        base_url: str,
        api_key: str,
        chat_model: str,
        embedding_model: str,
        timeout_seconds: float,
        stream_timeout_seconds: float,
        http_client: httpx.Client | None = None,
    ) -> None:
        self.provider_name = provider_name
        self.base_url = base_url.rstrip("/")
        self.api_key = api_key
        self.chat_model = chat_model
        self.embedding_model = embedding_model
        self.timeout_seconds = timeout_seconds
        self.stream_timeout_seconds = stream_timeout_seconds
        self._client = http_client or httpx.Client(base_url=self.base_url, timeout=timeout_seconds)

    def list_models(self) -> list[LLMModel]:
        return [
            LLMModel(
                id=self.chat_model,
                provider=self.provider_name,
                type="chat",
                max_tokens=8192,
                available=True,
                description=f"{self.provider_name} OpenAI-compatible chat model",
            ),
            LLMModel(
                id=self.embedding_model,
                provider=self.provider_name,
                type="embedding",
                max_tokens=4096,
                available=True,
                description=f"{self.provider_name} OpenAI-compatible embedding model",
            ),
        ]

    def chat(self, payload: LLMChatRequest, context: RequestContext) -> LLMChatResponse:
        body = self._chat_body(payload, stream=False)
        response = self._post("/chat/completions", json_body=body, context=context)
        try:
            data = response.json()
            choice = data["choices"][0]
            usage = data.get("usage", {})
            return LLMChatResponse(
                id=data.get("id", f"chatcmpl-{uuid4()}"),
                model=data.get("model", body["model"]),
                provider=self.provider_name,
                choices=[
                    ChatChoice(
                        index=int(choice.get("index", 0)),
                        message=ChatChoiceMessage(content=choice["message"]["content"]),
                        finish_reason=choice.get("finish_reason", "stop"),
                    )
                ],
                usage=Usage(
                    prompt_tokens=int(usage.get("prompt_tokens", 0)),
                    completion_tokens=int(usage.get("completion_tokens", 0)),
                    total_tokens=int(usage.get("total_tokens", 0)),
                ),
            )
        except Exception as exc:
            raise ServiceError(
                code=ErrorCode.UPSTREAM_UNAVAILABLE,
                message="provider returned an invalid chat response",
                status_code=503,
                details={"provider": self.provider_name, "endpoint": "/chat/completions", "error": str(exc)},
            ) from exc

    def stream_chat(self, payload: LLMChatRequest, context: RequestContext) -> Iterator[LLMChatStreamChunk]:
        body = self._chat_body(payload, stream=True)
        stream_id = f"chatcmpl-{uuid4()}"
        model = str(body["model"])
        try:
            with self._client.stream(
                "POST",
                "/chat/completions",
                headers=self._headers(context),
                json=body,
                timeout=self.stream_timeout_seconds,
            ) as response:
                if response.status_code >= 400:
                    raise _map_http_error(self.provider_name, "/chat/completions", response.status_code)
                for line in response.iter_lines():
                    event = self._parse_sse_line(line)
                    if event is None:
                        continue
                    if event == "[DONE]":
                        break
                    chunk = _safe_json_loads(event)
                    stream_id = str(chunk.get("id") or stream_id)
                    model = str(chunk.get("model") or model)
                    for choice in chunk.get("choices", []):
                        if not isinstance(choice, dict):
                            continue
                        delta = choice.get("delta") or {}
                        if not isinstance(delta, dict):
                            delta = {}
                        content = delta.get("content")
                        role = delta.get("role")
                        finish_reason = choice.get("finish_reason")
                        if content is None and role is None and finish_reason is None:
                            continue
                        yield LLMChatStreamChunk(
                            id=stream_id,
                            model=model,
                            provider=self.provider_name,
                            choices=[
                                LLMStreamChoice(
                                    index=int(choice.get("index", 0)),
                                    delta=LLMStreamChoiceDelta(role=role, content=content),
                                    finish_reason=finish_reason,
                                )
                            ],
                        )
        except ServiceError:
            raise
        except httpx.TimeoutException as exc:
            raise ServiceError(
                code=ErrorCode.UPSTREAM_TIMEOUT,
                message=f"{self.provider_name} stream timed out",
                status_code=504,
                details={"provider": self.provider_name, "endpoint": "/chat/completions"},
            ) from exc
        except httpx.HTTPError as exc:
            raise ServiceError(
                code=ErrorCode.UPSTREAM_UNAVAILABLE,
                message=f"{self.provider_name} stream is unavailable",
                status_code=503,
                details={"provider": self.provider_name, "endpoint": "/chat/completions", "error": str(exc)},
            ) from exc
        yield LLMChatStreamChunk(
            id=stream_id,
            model=model,
            provider=self.provider_name,
            choices=[LLMStreamChoice(delta=LLMStreamChoiceDelta(), finish_reason="stop")],
        )

    def embeddings(self, payload: LLMEmbeddingRequest, context: RequestContext) -> LLMEmbeddingResponse:
        response = self._post(
            "/embeddings",
            json_body={"model": payload.model or self.embedding_model, "input": payload.input},
            context=context,
        )
        try:
            data = response.json()
            items = data.get("data", [])
            inputs = [payload.input] if isinstance(payload.input, str) else payload.input
            return LLMEmbeddingResponse(
                model=data.get("model", payload.model or self.embedding_model),
                data=[
                    EmbeddingItem(
                        index=int(item.get("index", index)),
                        embedding=list(item["embedding"]),
                        text=inputs[index] if index < len(inputs) else "",
                    )
                    for index, item in enumerate(items)
                ],
                usage=data.get("usage", {}),
            )
        except Exception as exc:
            raise ServiceError(
                code=ErrorCode.UPSTREAM_UNAVAILABLE,
                message="provider returned an invalid embedding response",
                status_code=503,
                details={"provider": self.provider_name, "endpoint": "/embeddings", "error": str(exc)},
            ) from exc

    def rewrite(self, payload: RewriteRequest, context: RequestContext) -> RewriteResponse:
        request = LLMChatRequest(
            model=self.chat_model,
            messages=[
                {
                    "role": "system",
                    "content": "Rewrite the user query for enterprise knowledge retrieval. Return only the rewritten query.",
                },
                {"role": "user", "content": payload.query},
            ],
            temperature=0.0,
            max_tokens=256,
            route_hint=self.provider_name,
        )
        response = self.chat(request, context)
        rewritten = response.choices[0].message.content.strip() or _normalize_query(payload.query)
        return RewriteResponse(
            query=payload.query,
            rewritten_query=rewritten,
            changed=rewritten != payload.query,
            provider=self.provider_name,
            model=response.model,
            metadata={"strategy": "llm_rewrite"},
        )

    def rerank(self, payload: RerankRequest, _context: RequestContext) -> RerankResponse:
        ranked = sorted(
            (
                RerankResult(chunk_id=item.chunk_id, score=_overlap_score(payload.query, item.text))
                for item in payload.candidates
            ),
            key=lambda item: item.score,
            reverse=True,
        )
        return RerankResponse(provider=self.provider_name, model=self.chat_model, results=ranked)

    def health(self) -> str:
        return "configured" if self.api_key else "configured_without_key"

    def _chat_body(self, payload: LLMChatRequest, *, stream: bool) -> dict[str, object]:
        return {
            "model": payload.model or self.chat_model,
            "messages": [message.model_dump() for message in payload.messages],
            "temperature": payload.temperature,
            "max_tokens": payload.max_tokens,
            "top_p": payload.top_p,
            "stream": stream,
        }

    def _headers(self, context: RequestContext) -> dict[str, str]:
        headers = {
            "Content-Type": "application/json",
            "X-Trace-Id": context.trace_id,
            "X-Request-Id": context.request_id,
            "X-Domain-Id": context.domain_id,
        }
        if context.user_id:
            headers["X-User-Id"] = context.user_id
        if self.api_key:
            headers["Authorization"] = f"Bearer {self.api_key}"
        return headers

    def _post(self, path: str, *, json_body: dict[str, object], context: RequestContext) -> httpx.Response:
        try:
            response = self._client.post(path, headers=self._headers(context), json=json_body)
        except httpx.TimeoutException as exc:
            raise ServiceError(
                code=ErrorCode.UPSTREAM_TIMEOUT,
                message=f"{self.provider_name} request timed out",
                status_code=504,
                details={"provider": self.provider_name, "endpoint": path},
            ) from exc
        except httpx.HTTPError as exc:
            raise ServiceError(
                code=ErrorCode.UPSTREAM_UNAVAILABLE,
                message=f"{self.provider_name} is unavailable",
                status_code=503,
                details={"provider": self.provider_name, "endpoint": path, "error": str(exc)},
            ) from exc
        if response.status_code >= 400:
            raise _map_http_error(self.provider_name, path, response.status_code)
        return response

    @staticmethod
    def _parse_sse_line(line: str | bytes) -> str | None:
        text = line.decode("utf-8") if isinstance(line, bytes) else line
        text = text.strip()
        if not text or text.startswith(":"):
            return None
        if not text.startswith("data:"):
            return None
        return text.removeprefix("data:").strip()


class OllamaProvider(DeterministicProvider):
    def __init__(self) -> None:
        super().__init__("ollama", "qwen2:7b", "bge-m3")


class OpenAIProvider(DeterministicProvider):
    def __init__(self) -> None:
        super().__init__("openai", "gpt-4o-mini", "text-embedding-3-small")


class DeepSeekProvider(DeterministicProvider):
    def __init__(self) -> None:
        super().__init__("deepseek", "deepseek-v4-flash", "deepseek-v4-flash")


def build_provider_registry(settings: Settings) -> dict[str, LlmProvider]:
    """根据 ``Settings`` 注册 Mock 与已启用的真实 Provider。"""
    providers: dict[str, LlmProvider] = {}
    if settings.ROUTER_MOCK_ENABLED:
        providers.update(
            {
                "ollama": OllamaProvider(),
                "openai": OpenAIProvider(),
                "deepseek": DeepSeekProvider(),
            }
        )
    if settings.OPENAI_ENABLED:
        providers["openai"] = OpenAICompatibleProvider(
            provider_name="openai",
            base_url=settings.OPENAI_BASE_URL,
            api_key=settings.OPENAI_API_KEY,
            chat_model=settings.OPENAI_CHAT_MODEL,
            embedding_model=settings.OPENAI_EMBEDDING_MODEL,
            timeout_seconds=settings.CHAT_TIMEOUT_SECONDS,
            stream_timeout_seconds=settings.STREAM_TIMEOUT_SECONDS,
        )
    if settings.DEEPSEEK_ENABLED:
        providers["deepseek"] = OpenAICompatibleProvider(
            provider_name="deepseek",
            base_url=settings.DEEPSEEK_BASE_URL,
            api_key=settings.DEEPSEEK_API_KEY,
            chat_model=settings.DEEPSEEK_CHAT_MODEL,
            embedding_model=settings.DEEPSEEK_EMBEDDING_MODEL,
            timeout_seconds=settings.CHAT_TIMEOUT_SECONDS,
            stream_timeout_seconds=settings.STREAM_TIMEOUT_SECONDS,
        )
    if settings.OLLAMA_ENABLED:
        providers["ollama"] = OpenAICompatibleProvider(
            provider_name="ollama",
            base_url=settings.OLLAMA_BASE_URL,
            api_key=settings.OLLAMA_API_KEY,
            chat_model=settings.OLLAMA_CHAT_MODEL,
            embedding_model=settings.OLLAMA_EMBEDDING_MODEL,
            timeout_seconds=settings.CHAT_TIMEOUT_SECONDS,
            stream_timeout_seconds=settings.STREAM_TIMEOUT_SECONDS,
        )
    return providers

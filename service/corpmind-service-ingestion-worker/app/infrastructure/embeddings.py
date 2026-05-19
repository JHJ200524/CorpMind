"""Embedding 提供方：LLM-Router HTTP 客户端。"""

from __future__ import annotations

from typing import Any

import httpx

from app.contracts.messages import IngestionTaskMessage
from app.contracts.models import ChunkRecord
from app.domain.ports import EmbeddingProvider
from app.infrastructure.defaults import EmbeddingError


class HttpLlmRouterEmbeddingProvider(EmbeddingProvider):
    def __init__(
        self,
        *,
        base_url: str,
        timeout_seconds: float,
        internal_api_token: str,
        model: str,
        http_client: httpx.Client | None = None,
    ) -> None:
        self.model = model
        self.internal_api_token = internal_api_token
        self._client = http_client or httpx.Client(base_url=base_url.rstrip("/"), timeout=timeout_seconds)

    def embed(self, chunks: list[ChunkRecord], message: IngestionTaskMessage) -> list[list[float]]:
        if not chunks:
            raise EmbeddingError("no chunks to embed")
        body = {"model": self.model, "input": [chunk.content_text for chunk in chunks]}
        try:
            response = self._client.post(
                "/api/v1/llm/embeddings",
                headers=self._headers(message),
                json=body,
            )
        except httpx.HTTPError as exc:
            raise EmbeddingError(f"llm-router embedding request failed: {exc}") from exc
        if response.status_code >= 400:
            raise EmbeddingError(f"llm-router embedding request returned HTTP {response.status_code}")

        try:
            payload = response.json()
            items = sorted(payload["data"], key=lambda item: int(item["index"]))
            embeddings = [_embedding(item) for item in items]
        except Exception as exc:
            raise EmbeddingError(f"invalid llm-router embedding response: {exc}") from exc

        if len(embeddings) != len(chunks):
            raise EmbeddingError("llm-router returned an unexpected embedding count")
        return embeddings

    def _headers(self, message: IngestionTaskMessage) -> dict[str, str]:
        return {
            "Authorization": f"Bearer {self.internal_api_token}",
            "X-Domain-Id": str(message.domain_id),
            "X-Trace-Id": message.trace_id or f"ingestion-task-{message.task_id}",
            "X-Request-Id": message.trace_id or f"ingestion-task-{message.task_id}",
        }


def _embedding(item: dict[str, Any]) -> list[float]:
    value = item.get("embedding")
    if not isinstance(value, list) or not value:
        raise ValueError("embedding is empty")
    return [float(number) for number in value]

"""向量存储：内存 dict 与 Qdrant HTTP upsert。"""

from __future__ import annotations

from uuid import NAMESPACE_URL, uuid5

import httpx

from app.contracts.messages import IngestionTaskMessage
from app.contracts.models import ChunkRecord
from app.domain.ports import VectorStore
from app.infrastructure.defaults import VectorStoreError


class QdrantVectorStore(VectorStore):
    def __init__(
        self,
        *,
        base_url: str,
        collection_prefix: str,
        api_key: str,
        vector_size: int,
        distance: str,
        timeout_seconds: float,
        http_client: httpx.Client | None = None,
    ) -> None:
        self.collection_prefix = collection_prefix
        self.api_key = api_key
        self.vector_size = vector_size
        self.distance = distance
        self._client = http_client or httpx.Client(base_url=base_url.rstrip("/"), timeout=timeout_seconds)

    def upsert(
        self,
        message: IngestionTaskMessage,
        chunks: list[ChunkRecord],
        embeddings: list[list[float]],
    ) -> None:
        if len(chunks) != len(embeddings):
            raise VectorStoreError("chunk/vector length mismatch")
        if not chunks:
            raise VectorStoreError("no chunks to upsert")

        vector_size = len(embeddings[0])
        self._ensure_collection(message, vector_size)
        points = []
        for chunk, embedding in zip(chunks, embeddings, strict=True):
            if len(embedding) != vector_size:
                raise VectorStoreError("embedding dimensions are inconsistent")
            points.append(
                {
                    "id": _point_id(str(message.domain_id), chunk.chunk_id),
                    "vector": embedding,
                    "payload": {
                        "chunk_id": chunk.chunk_id,
                        "domain_id": str(message.domain_id),
                        "kb_id": str(message.kb_id),
                        "doc_id": str(message.document_id),
                        "doc_name": message.source_name,
                        "text": chunk.content_text,
                        "page_number": chunk.page_number,
                        "chunk_index": chunk.chunk_index,
                        "metadata": chunk.metadata_json,
                    },
                }
            )

        response = self._client.put(
            f"/collections/{self._collection_name(message)}/points",
            headers=self._headers(),
            params={"wait": "true"},
            json={"points": points},
        )
        if response.status_code >= 400:
            raise VectorStoreError(f"qdrant upsert returned HTTP {response.status_code}: {response.text[:300]}")

    def _ensure_collection(self, message: IngestionTaskMessage, vector_size: int) -> None:
        collection = self._collection_name(message)
        response = self._client.get(f"/collections/{collection}", headers=self._headers())
        if response.status_code == 200:
            return
        if response.status_code not in {404, 400}:
            raise VectorStoreError(f"qdrant collection lookup returned HTTP {response.status_code}")
        create = self._client.put(
            f"/collections/{collection}",
            headers=self._headers(),
            json={"vectors": {"size": vector_size or self.vector_size, "distance": self.distance}},
        )
        if create.status_code >= 400:
            raise VectorStoreError(f"qdrant collection create returned HTTP {create.status_code}: {create.text[:300]}")

    def _collection_name(self, message: IngestionTaskMessage) -> str:
        return f"{self.collection_prefix}_{message.domain_id}"

    def _headers(self) -> dict[str, str]:
        headers = {"Content-Type": "application/json"}
        if self.api_key:
            headers["api-key"] = self.api_key
        return headers


def _point_id(domain_id: str, chunk_id: str) -> str:
    return str(uuid5(NAMESPACE_URL, f"corpmind:{domain_id}:{chunk_id}"))

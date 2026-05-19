"""MVP 默认实现：内存向量/状态、滑动窗口分块、确定性 embedding。"""

import hashlib
from dataclasses import dataclass

from app.contracts.messages import IngestionTaskMessage
from app.contracts.models import ChunkRecord, FailureCategory, TaskStatus
from app.domain.ports import Chunker, EmbeddingProvider, Parser, ProjectionStore, TaskStateUpdater, VectorStore


class UnsupportedDocumentError(Exception):
    pass


class ChunkingError(Exception):
    pass


class EmbeddingError(Exception):
    pass


class VectorStoreError(Exception):
    pass


class ProjectionStoreError(Exception):
    pass


class PlainTextParser(Parser):
    def parse(self, message: IngestionTaskMessage) -> str:
        if message.document_type not in {"txt", "md", "pdf"}:
            raise UnsupportedDocumentError(f"unsupported document type: {message.document_type}")
        return f"{message.source_name}\nCorpMind indexed content from {message.object_key}"


class SlidingWindowChunker(Chunker):
    def chunk(self, text: str, message: IngestionTaskMessage) -> list[ChunkRecord]:
        if message.chunk_size <= 0:
            raise ChunkingError("chunk_size must be positive")
        if message.chunk_overlap < 0:
            raise ChunkingError("chunk_overlap must not be negative")
        if message.chunk_overlap >= message.chunk_size:
            raise ChunkingError("chunk_overlap must be smaller than chunk_size")

        step = max(1, message.chunk_size - message.chunk_overlap)
        text = text.strip()
        if not text:
            raise ChunkingError("parsed document is empty")

        chunks = []
        for index, start in enumerate(range(0, len(text), step)):
            window = text[start : start + message.chunk_size]
            if not window:
                continue
            chunks.append(
                ChunkRecord(
                    chunk_id=f"{message.document_id}-{message.version}-{index}",
                    domain_id=str(message.domain_id),
                    kb_id=str(message.kb_id),
                    doc_id=str(message.document_id),
                    doc_name=message.source_name,
                    chunk_index=index,
                    page_number=1,
                    content_text=window,
                    metadata_json={
                        "trace_id": message.trace_id,
                        "chunk_strategy": message.chunk_strategy,
                        "tags": message.tags,
                        "uploaded_by": message.uploaded_by,
                    },
                )
            )
        return chunks


class DeterministicEmbeddingProvider(EmbeddingProvider):
    def embed(self, chunks: list[ChunkRecord], message: IngestionTaskMessage) -> list[list[float]]:
        if not chunks:
            raise EmbeddingError("no chunks to embed")
        vectors = []
        for chunk in chunks:
            digest = hashlib.sha256(f"{message.domain_id}:{chunk.chunk_id}".encode("utf-8")).digest()
            vectors.append([round(digest[index] / 255.0, 6) for index in range(6)])
        return vectors


class InMemoryVectorStore(VectorStore):
    def __init__(self, collection_name: str = "corpmind_documents") -> None:
        self.collection_name = collection_name
        self.records: dict[str, dict[str, object]] = {}

    def upsert(
        self,
        message: IngestionTaskMessage,
        chunks: list[ChunkRecord],
        embeddings: list[list[float]],
    ) -> None:
        if len(chunks) != len(embeddings):
            raise VectorStoreError("chunk/vector length mismatch")
        for chunk, embedding in zip(chunks, embeddings, strict=True):
            self.records[chunk.chunk_id] = {
                "collection": self.collection_name,
                "domain_id": message.domain_id,
                "embedding": embedding,
            }


class InMemoryProjectionStore(ProjectionStore):
    def __init__(self) -> None:
        self.document_chunks_projection: dict[str, ChunkRecord] = {}
        self.document_keyword_projection: dict[str, str] = {}

    def upsert(self, message: IngestionTaskMessage, chunks: list[ChunkRecord]) -> None:
        for chunk in chunks:
            self.document_chunks_projection[chunk.chunk_id] = chunk
            self.document_keyword_projection[chunk.chunk_id] = chunk.content_text


class InMemoryTaskStateUpdater(TaskStateUpdater):
    def __init__(self) -> None:
        self.history: list[tuple[int, TaskStatus, FailureCategory | None]] = []

    def update(
        self,
        message: IngestionTaskMessage,
        status: TaskStatus,
        failure_category: FailureCategory | None,
        *,
        progress: int | None = None,
        error_message: str | None = None,
        chunks_written: int = 0,
        vectors_written: int = 0,
    ) -> None:
        self.history.append((message.task_id, status, failure_category))


class NoopProjectionStore(ProjectionStore):
    def upsert(self, message: IngestionTaskMessage, chunks: list[ChunkRecord]) -> None:
        return None

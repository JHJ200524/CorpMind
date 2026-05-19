"""按 ``INGESTION_WORKER_BACKEND`` 组装 ``IngestionWorkerService``。"""

from functools import lru_cache

from app.application.service import IngestionWorkerService
from app.core.config import get_settings
from app.infrastructure.defaults import (
    DeterministicEmbeddingProvider,
    InMemoryProjectionStore,
    InMemoryTaskStateUpdater,
    InMemoryVectorStore,
    NoopProjectionStore,
    PlainTextParser,
    SlidingWindowChunker,
)
from app.infrastructure.embeddings import HttpLlmRouterEmbeddingProvider
from app.infrastructure.parsers import MinioDocumentParser
from app.infrastructure.state import PostgresTaskStateUpdater
from app.infrastructure.vector_store import QdrantVectorStore


@lru_cache
def get_worker_service() -> IngestionWorkerService:
    """内存 MVP 流水线（stub 解析 + 确定性向量）。"""
    settings = get_settings()
    return IngestionWorkerService(
        parser=PlainTextParser(),
        chunker=SlidingWindowChunker(),
        embedding_provider=DeterministicEmbeddingProvider(),
        vector_store=InMemoryVectorStore(collection_name=f"{settings.QDRANT_COLLECTION_PREFIX}_documents"),
        projection_store=InMemoryProjectionStore(),
        task_state_updater=InMemoryTaskStateUpdater(),
    )


@lru_cache
def get_integrated_worker_service() -> IngestionWorkerService:
    """集成模式：MinIO / Qdrant / Postgres / LLM-Router 按配置切换。"""
    settings = get_settings()
    return IngestionWorkerService(
        parser=(
            MinioDocumentParser(
                endpoint=settings.MINIO_ENDPOINT,
                access_key=settings.MINIO_ACCESS_KEY,
                secret_key=settings.MINIO_SECRET_KEY,
                bucket=settings.MINIO_BUCKET,
                max_bytes=settings.INGESTION_MAX_TEXT_BYTES,
            )
            if settings.INGESTION_PARSER_BACKEND == "minio"
            else PlainTextParser()
        ),
        chunker=SlidingWindowChunker(),
        embedding_provider=(
            HttpLlmRouterEmbeddingProvider(
                base_url=settings.LLM_ROUTER_BASE_URL,
                timeout_seconds=settings.LLM_ROUTER_TIMEOUT_SECONDS,
                internal_api_token=settings.INTERNAL_API_TOKEN,
                model=settings.LLM_ROUTER_EMBEDDING_MODEL,
            )
            if settings.LLM_ROUTER_BASE_URL.strip().lower() != "stub"
            else DeterministicEmbeddingProvider()
        ),
        vector_store=(
            QdrantVectorStore(
                base_url=settings.QDRANT_URL,
                collection_prefix=settings.QDRANT_COLLECTION_PREFIX,
                api_key=settings.QDRANT_API_KEY,
                vector_size=settings.QDRANT_VECTOR_SIZE,
                distance=settings.QDRANT_DISTANCE,
                timeout_seconds=settings.LLM_ROUTER_TIMEOUT_SECONDS,
            )
            if settings.INGESTION_VECTOR_BACKEND == "qdrant"
            else InMemoryVectorStore(collection_name=f"{settings.QDRANT_COLLECTION_PREFIX}_documents")
        ),
        projection_store=NoopProjectionStore(),
        task_state_updater=(
            PostgresTaskStateUpdater(dsn=settings.POSTGRES_DSN)
            if settings.INGESTION_STATE_BACKEND == "postgres"
            else InMemoryTaskStateUpdater()
        ),
    )


def get_configured_worker_service() -> IngestionWorkerService:
    """根据 ``INGESTION_WORKER_BACKEND`` 返回对应服务实例。"""
    settings = get_settings()
    if settings.INGESTION_WORKER_BACKEND == "integrated":
        return get_integrated_worker_service()
    return get_worker_service()

"""Ingestion-Worker 运行时配置。"""

from functools import lru_cache
from typing import Literal

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    """入库工作节点配置：消息流、解析、向量、状态回写等。"""

    APP_NAME: str = "corpmind-service-ingestion-worker"  # 服务名
    APP_ENV: str = "dev"
    APP_PORT: int = 8093  # HTTP 健康检查端口
    LOG_LEVEL: str = "INFO"
    HEADER_TRACE_ID: str = "X-Trace-Id"
    HEADER_DOMAIN_ID: str = "X-Domain-Id"
    HEADER_USER_ID: str = "X-User-Id"
    HEADER_REQUEST_ID: str = "X-Request-Id"
    INTERNAL_API_TOKEN: str = "internal-dev-token"  # 调用 LLM-Router 时使用
    REDIS_URL: str = "redis://localhost:6379/0"  # Redis Stream 消费
    POSTGRES_DSN: str = "postgresql://postgres:root@localhost:5432/corpmind"  # 任务状态回写
    QDRANT_URL: str = "http://localhost:6333"
    QDRANT_API_KEY: str = ""
    QDRANT_COLLECTION_PREFIX: str = "corpmind"
    QDRANT_VECTOR_SIZE: int = 6  # 与 embedding 维度一致（MVP 可为小向量）
    QDRANT_DISTANCE: str = "Cosine"
    MINIO_ENDPOINT: str = "http://localhost:9000"
    MINIO_ACCESS_KEY: str = "minioadmin"
    MINIO_SECRET_KEY: str = "minioadmin"
    MINIO_BUCKET: str = "rag-source-files"
    LLM_ROUTER_BASE_URL: str = "stub"  # stub 或 LLM-Router 地址
    LLM_ROUTER_EMBEDDING_MODEL: str = "bge-m3"
    LLM_ROUTER_TIMEOUT_SECONDS: float = 30.0
    INGESTION_WORKER_BACKEND: Literal["memory", "integrated"] = "memory"  # 组装模式
    INGESTION_VECTOR_BACKEND: Literal["memory", "qdrant"] = "memory"
    INGESTION_STATE_BACKEND: Literal["memory", "postgres"] = "memory"
    INGESTION_PARSER_BACKEND: Literal["stub", "minio"] = "stub"
    INGESTION_STREAM_KEY: str = "corpmind:ingestion:tasks"
    INGESTION_STREAM_GROUP: str = "corpmind-ingestion-worker"
    INGESTION_STREAM_CONSUMER: str = "worker-1"
    INGESTION_STREAM_BLOCK_MS: int = 5000  # XREADGROUP 阻塞毫秒
    INGESTION_STREAM_COUNT: int = 1  # 每次拉取条数
    INGESTION_EMPTY_POLL_SLEEP_SECONDS: float = 1.0  # 无消息时休眠
    INGESTION_MAX_TEXT_BYTES: int = 20 * 1024 * 1024  # 解析体积上限

    model_config = SettingsConfigDict(env_file=".env", env_file_encoding="utf-8", extra="ignore")


@lru_cache
def get_settings() -> Settings:
    """进程级单例配置。"""
    return Settings()

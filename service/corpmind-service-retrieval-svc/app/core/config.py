"""Retrieval-Svc 运行时配置（环境变量 / ``.env``）。"""

from functools import lru_cache

from typing import Literal

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    """检索服务全量配置项。

    向量与关键词后端可独立切换；``LLM_ROUTER_BASE_URL=stub`` 时使用本地 Stub 改写/重排。
    """

    APP_NAME: str = "corpmind-service-retrieval-svc"  # 服务名，健康检查与日志
    APP_ENV: str = "dev"  # 环境标识
    APP_PORT: int = 8090  # HTTP 监听端口
    LOG_LEVEL: str = "INFO"  # 根 Logger 级别
    HEADER_TRACE_ID: str = "X-Trace-Id"
    HEADER_DOMAIN_ID: str = "X-Domain-Id"  # 租户域，必填
    HEADER_USER_ID: str = "X-User-Id"
    HEADER_REQUEST_ID: str = "X-Request-Id"
    INTERNAL_API_TOKEN: str = "internal-dev-token"  # 服务间 Bearer
    REDIS_URL: str = "redis://localhost:6379/0"  # 预留，当前检索主链路未强依赖
    QDRANT_URL: str = "http://localhost:6333"
    QDRANT_API_KEY: str = ""
    QDRANT_COLLECTION_PREFIX: str = "corpmind"  # 集合名前缀，实际为 {prefix}_{domain_id}
    LLM_ROUTER_BASE_URL: str = "stub"  # stub 或 LLM-Router HTTP 根地址
    LLM_ROUTER_TIMEOUT_SECONDS: float = 10.0
    RETRIEVAL_TIMEOUT_SECONDS: float = 5.0  # Qdrant HTTP 超时
    RETRIEVAL_TOP_K_DEFAULT: int = 10
    RETRIEVAL_VECTOR_BACKEND: Literal["memory", "qdrant"] = "memory"
    RETRIEVAL_KEYWORD_BACKEND: Literal["memory_bm25"] = "memory_bm25"
    RETRIEVAL_RECALL_MULTIPLIER: int = 3  # 召回阶段放大 top_k，融合后再截断
    RETRIEVAL_VECTOR_FALLBACK_ENABLED: bool = True  # 向量失败时是否降级为仅关键词
    RETRIEVAL_RERANK_FALLBACK_ENABLED: bool = True  # 重排失败时是否保留检索分

    model_config = SettingsConfigDict(env_file=".env", env_file_encoding="utf-8", extra="ignore")


@lru_cache
def get_settings() -> Settings:
    """进程级单例配置。"""
    return Settings()

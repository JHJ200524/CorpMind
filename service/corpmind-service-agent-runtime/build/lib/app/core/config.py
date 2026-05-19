from functools import lru_cache

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    APP_NAME: str = "corpmind-service-agent-runtime"
    APP_ENV: str = "dev"
    APP_PORT: int = 8091
    GRPC_PORT: int = 9091
    GRPC_ENABLED: bool = True
    LOG_LEVEL: str = "INFO"
    HEADER_TRACE_ID: str = "X-Trace-Id"
    HEADER_DOMAIN_ID: str = "X-Domain-Id"
    HEADER_USER_ID: str = "X-User-Id"
    HEADER_REQUEST_ID: str = "X-Request-Id"
    INTERNAL_API_TOKEN: str = "internal-dev-token"
    REDIS_URL: str = "redis://localhost:6379/0"
    AGENT_SESSION_STORE: str = "memory"
    AGENT_SESSION_TTL_SECONDS: int = 3600
    LLM_ROUTER_BASE_URL: str = "stub"
    LLM_ROUTER_TIMEOUT_SECONDS: float = 10.0
    LLM_ROUTER_CHAT_MODEL: str = "qwen2:7b"
    RETRIEVAL_BASE_URL: str = "stub"
    RETRIEVAL_TIMEOUT_SECONDS: float = 5.0

    model_config = SettingsConfigDict(env_file=".env", env_file_encoding="utf-8", extra="ignore")


@lru_cache
def get_settings() -> Settings:
    return Settings()

"""LLM-Router 运行时配置（环境变量 / ``.env``）。"""

from functools import lru_cache

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    """模型路由服务全量配置。

    ``ROUTER_MOCK_ENABLED`` 为 True 时优先使用确定性 Provider；
    各 ``*_ENABLED`` 控制是否注册真实 HTTP Provider。
    """

    APP_NAME: str = "corpmind-service-llm-router"  # 服务名
    APP_ENV: str = "dev"
    APP_PORT: int = 8092  # HTTP 端口
    LOG_LEVEL: str = "INFO"
    HEADER_TRACE_ID: str = "X-Trace-Id"
    HEADER_DOMAIN_ID: str = "X-Domain-Id"
    HEADER_USER_ID: str = "X-User-Id"
    HEADER_REQUEST_ID: str = "X-Request-Id"
    INTERNAL_API_TOKEN: str = "internal-dev-token"
    HTTP_CLIENT_TIMEOUT_SECONDS: float = 10.0  # 通用 HTTP 超时
    CHAT_TIMEOUT_SECONDS: float = 60.0
    EMBEDDING_TIMEOUT_SECONDS: float = 30.0
    STREAM_TIMEOUT_SECONDS: float = 120.0  # 流式 chat 超时
    ROUTER_DEFAULT_CHAT_PROVIDER: str = "openai"  # chat workload 默认
    ROUTER_DEFAULT_EMBEDDING_PROVIDER: str = "ollama"
    ROUTER_DEFAULT_REWRITE_PROVIDER: str = "openai"
    ROUTER_DEFAULT_RERANK_PROVIDER: str = "deepseek"
    ROUTER_MOCK_ENABLED: bool = True  # 是否注册 Deterministic/Mock Provider
    OPENAI_ENABLED: bool = False
    OPENAI_BASE_URL: str = "https://api.openai.com/v1"
    OPENAI_API_KEY: str = ""
    OPENAI_CHAT_MODEL: str = "gpt-4o-mini"
    OPENAI_EMBEDDING_MODEL: str = "text-embedding-3-small"
    DEEPSEEK_ENABLED: bool = False
    DEEPSEEK_BASE_URL: str = "https://api.deepseek.com"
    DEEPSEEK_API_KEY: str = ""
    DEEPSEEK_CHAT_MODEL: str = "deepseek-v4-flash"
    DEEPSEEK_EMBEDDING_MODEL: str = "deepseek-v4-flash"
    OLLAMA_ENABLED: bool = False
    OLLAMA_BASE_URL: str = "http://localhost:11434/v1"
    OLLAMA_API_KEY: str = "ollama"
    OLLAMA_CHAT_MODEL: str = "qwen2:7b"
    OLLAMA_EMBEDDING_MODEL: str = "bge-m3"

    model_config = SettingsConfigDict(env_file=".env", env_file_encoding="utf-8", extra="ignore")


@lru_cache
def get_settings() -> Settings:
    """进程级单例配置。"""
    return Settings()

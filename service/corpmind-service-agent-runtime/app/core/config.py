"""运行时配置（环境变量 / ``.env``）。

通过 ``pydantic-settings`` 加载；敏感项如 ``INTERNAL_API_TOKEN`` 仅用于服务间调用，
不替代 Gateway 对终端用户的 JWT 鉴权。
"""

from functools import lru_cache

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    """Agent Runtime 全量配置项。

    生产环境应通过环境变量或 Nacos 注入，避免将密钥写入镜像。
    环境变量名与字段名一致（大写）；``stub`` 表示使用内存/Stub 适配器。
    """

    APP_NAME: str = "corpmind-service-agent-runtime"  # 服务名，健康检查与日志
    APP_ENV: str = "dev"  # 环境标识：dev / staging / prod
    APP_PORT: int = 8091  # HTTP 监听端口（由 Uvicorn 脚本读取）
    GRPC_PORT: int = 9091  # gRPC 监听端口（与 Java 侧 metadata 约定独立）
    GRPC_ENABLED: bool = True  # 为 False 时仅提供 HTTP，不拉起 gRPC Server
    LOG_LEVEL: str = "INFO"  # 根 Logger 级别
    HEADER_TRACE_ID: str = "X-Trace-Id"  # 追踪 ID 头名
    HEADER_DOMAIN_ID: str = "X-Domain-Id"  # 租户域 ID（必填）
    HEADER_USER_ID: str = "X-User-Id"  # 用户 ID（可选）
    HEADER_REQUEST_ID: str = "X-Request-Id"  # 单次请求 ID
    INTERNAL_API_TOKEN: str = "internal-dev-token"  # 服务间 Bearer，非终端 JWT
    REDIS_URL: str = "redis://localhost:6379/0"  # AGENT_SESSION_STORE=redis 时使用
    AGENT_SESSION_STORE: str = "memory"  # memory | redis
    AGENT_SESSION_TTL_SECONDS: int = 3600  # 会话键过期秒数
    LLM_ROUTER_BASE_URL: str = "stub"  # stub 或 LLM-Router HTTP 根地址
    LLM_ROUTER_TIMEOUT_SECONDS: float = 10.0
    LLM_ROUTER_STREAM_TIMEOUT_SECONDS: float = 120.0
    LLM_ROUTER_CHAT_MODEL: str = "qwen2:7b"  # 调用 LLM-Router 时的默认 model
    RETRIEVAL_BASE_URL: str = "stub"  # stub 或 Retrieval-Svc HTTP 根地址
    RETRIEVAL_TIMEOUT_SECONDS: float = 5.0

    model_config = SettingsConfigDict(env_file=".env", env_file_encoding="utf-8", extra="ignore")


@lru_cache
def get_settings() -> Settings:
    """进程级单例配置（``lru_cache`` 保证只解析一次环境）。"""
    return Settings()

"""按 workload 与 route_hint 解析目标 Provider 名称。"""

from app.core.config import Settings
from app.core.errors import ErrorCode, ServiceError


class RouteResolver:
    """Provider 路由解析器：显式 ``route_hint`` 优先，否则读配置默认值。"""

    def __init__(self, settings: Settings) -> None:
        self.settings = settings

    def resolve(self, workload: str, route_hint: str | None = None) -> str:
        """返回 Provider 注册名（如 openai、ollama、deepseek）。

        Args:
            workload: chat | embedding | rewrite | rerank。
            route_hint: 请求体指定的 Provider，非空时直接采用。

        Raises:
            ServiceError: 未知 workload 时 400。
        """
        if route_hint:
            return route_hint

        if workload == "chat":
            return self.settings.ROUTER_DEFAULT_CHAT_PROVIDER
        if workload == "embedding":
            return self.settings.ROUTER_DEFAULT_EMBEDDING_PROVIDER
        if workload == "rewrite":
            return self.settings.ROUTER_DEFAULT_REWRITE_PROVIDER
        if workload == "rerank":
            return self.settings.ROUTER_DEFAULT_RERANK_PROVIDER

        raise ServiceError(
            code=ErrorCode.VALIDATION_ERROR,
            message=f"unsupported workload '{workload}'",
            details={"workload": workload},
            status_code=400,
        )

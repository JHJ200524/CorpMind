"""LLM 路由应用服务：按 workload 选择 Provider 并委托调用。"""

from collections.abc import Iterator

from app.application.routing import RouteResolver
from app.contracts.schemas import (
    LLMChatRequest,
    LLMChatResponse,
    LLMChatStreamChunk,
    LLMEmbeddingRequest,
    LLMEmbeddingResponse,
    LLMModelCatalogResponse,
    RerankRequest,
    RerankResponse,
    RewriteRequest,
    RewriteResponse,
)
from app.core.config import Settings
from app.core.errors import ErrorCode, ServiceError
from app.core.trace import RequestContext
from app.domain.providers import LlmProvider


class LlmRouterService:
    """统一 chat / embedding / rewrite / rerank 入口。"""

    def __init__(self, settings: Settings, providers: dict[str, LlmProvider]) -> None:
        """注入配置与已注册的 Provider 字典（键为 provider 名）。"""
        self.settings = settings
        self.providers = providers
        self.route_resolver = RouteResolver(settings)

    def _provider(self, workload: str, route_hint: str | None = None) -> LlmProvider:
        """解析 workload 对应 Provider；未注册时 503。"""
        provider_name = self.route_resolver.resolve(workload=workload, route_hint=route_hint)
        provider = self.providers.get(provider_name)
        if provider is None:
            raise ServiceError(
                code=ErrorCode.UPSTREAM_UNAVAILABLE,
                message=f"provider '{provider_name}' is not configured",
                details={"provider": provider_name},
                status_code=503,
            )
        return provider

    def chat(self, payload: LLMChatRequest, context: RequestContext) -> LLMChatResponse:
        """同步 Chat Completions。"""
        provider = self._provider("chat", payload.route_hint)
        return provider.chat(payload, context)

    def stream_chat(self, payload: LLMChatRequest, context: RequestContext) -> Iterator[LLMChatStreamChunk]:
        """流式 Chat Completions，产出 OpenAI 风格 chunk。"""
        provider = self._provider("chat", payload.route_hint)
        return provider.stream_chat(payload, context)

    def embeddings(self, payload: LLMEmbeddingRequest, context: RequestContext) -> LLMEmbeddingResponse:
        """文本向量化。"""
        provider = self._provider("embedding")
        return provider.embeddings(payload, context)

    def rewrite(self, payload: RewriteRequest, context: RequestContext) -> RewriteResponse:
        """查询改写。"""
        provider = self._provider("rewrite")
        return provider.rewrite(payload, context)

    def rerank(self, payload: RerankRequest, context: RequestContext) -> RerankResponse:
        """候选重排。"""
        provider = self._provider("rerank")
        return provider.rerank(payload, context)

    def models(self, _context: RequestContext) -> LLMModelCatalogResponse:
        """聚合所有 Provider 的模型目录。"""
        models = []
        for provider in self.providers.values():
            models.extend(provider.list_models())
        return LLMModelCatalogResponse(models=models)

    def health(self) -> dict[str, str]:
        """各 Provider 健康状态。"""
        return {name: provider.health() for name, provider in self.providers.items()}

    def ready(self) -> dict[str, str]:
        """各 workload 默认 Provider 是否存在于注册表。"""
        checks = {}
        for workload in ("chat", "embedding", "rewrite", "rerank"):
            provider_name = self.route_resolver.resolve(workload=workload)
            checks[workload] = "ready" if provider_name in self.providers else f"missing:{provider_name}"
        return checks

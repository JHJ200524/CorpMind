"""FastAPI 依赖：请求上下文与 ``LlmRouterService`` 单例。"""

from functools import lru_cache

from fastapi import Depends, Request

from app.application.service import LlmRouterService
from app.core.config import Settings, get_settings
from app.core.headers import build_request_context, verify_internal_token
from app.core.trace import RequestContext
from app.domain.providers import LlmProvider
from app.infrastructure.providers import build_provider_registry


def get_request_context(
    request: Request,
    settings: Settings = Depends(get_settings),
) -> RequestContext:
    """校验内网 Token 并构建 ``RequestContext``。"""
    verify_internal_token(request, settings)
    context = build_request_context(request, settings)
    request.state.request_context = context
    return context


@lru_cache
def _provider_registry() -> dict[str, LlmProvider]:
    """按配置注册 Provider（进程单例）。"""
    return build_provider_registry(get_settings())


@lru_cache
def _router_service() -> LlmRouterService:
    """组装 ``LlmRouterService``。"""
    settings = get_settings()
    return LlmRouterService(settings=settings, providers=_provider_registry())


def get_router_service() -> LlmRouterService:
    """供路由与健康检查使用的服务单例。"""
    return _router_service()

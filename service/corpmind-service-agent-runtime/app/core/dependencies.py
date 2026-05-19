"""FastAPI 依赖注入：请求上下文与应用服务单例组装。

根据 ``Settings`` 在 Stub 与 HTTP 网关、内存与 Redis 会话之间切换实现，
便于本地开发与集成测试。
"""

from functools import lru_cache

from fastapi import Depends, Request

from app.application.service import AgentRuntimeService
from app.core.config import Settings, get_settings
from app.core.headers import build_request_context, verify_internal_token
from app.core.trace import RequestContext
from app.domain.ports import LlmRouterGateway, RetrievalGateway, SessionStore
from app.infrastructure.gateways import (
    HttpLlmRouterGateway,
    HttpRetrievalGateway,
    StubLlmRouterGateway,
    StubRetrievalGateway,
)
from app.infrastructure.session_store import InMemorySessionStore, RedisSessionStore
from app.infrastructure.sse import DefaultSseEventPublisher


def get_request_context(
    request: Request,
    settings: Settings = Depends(get_settings),
) -> RequestContext:
    """校验内部 Token 并构建链路上下文，写入 ``request.state.request_context``。"""
    verify_internal_token(request, settings)
    context = build_request_context(request, settings)
    request.state.request_context = context
    return context


@lru_cache
def _session_store() -> SessionStore:
    """按配置选择 Redis 或进程内会话仓储（进程单例）。"""
    settings = get_settings()
    if settings.AGENT_SESSION_STORE.lower() == "redis":
        return RedisSessionStore.from_url(
            redis_url=settings.REDIS_URL,
            ttl_seconds=settings.AGENT_SESSION_TTL_SECONDS,
        )
    return InMemorySessionStore()


@lru_cache
def _retrieval_gateway() -> RetrievalGateway:
    """检索端口实现：``RETRIEVAL_BASE_URL=stub`` 时为 Stub，否则 HTTP 客户端。"""
    settings = get_settings()
    if settings.RETRIEVAL_BASE_URL.strip().lower() == "stub":
        return StubRetrievalGateway()
    return HttpRetrievalGateway(
        base_url=settings.RETRIEVAL_BASE_URL,
        timeout_seconds=settings.RETRIEVAL_TIMEOUT_SECONDS,
        internal_api_token=settings.INTERNAL_API_TOKEN,
    )


@lru_cache
def _llm_gateway() -> LlmRouterGateway:
    """LLM 端口实现：``LLM_ROUTER_BASE_URL=stub`` 时为 Stub，否则 HTTP 客户端。"""
    settings = get_settings()
    if settings.LLM_ROUTER_BASE_URL.strip().lower() == "stub":
        return StubLlmRouterGateway()
    return HttpLlmRouterGateway(
        base_url=settings.LLM_ROUTER_BASE_URL,
        timeout_seconds=settings.LLM_ROUTER_TIMEOUT_SECONDS,
        internal_api_token=settings.INTERNAL_API_TOKEN,
        model=settings.LLM_ROUTER_CHAT_MODEL,
        stream_timeout_seconds=settings.LLM_ROUTER_STREAM_TIMEOUT_SECONDS,
    )


@lru_cache
def _agent_runtime_service() -> AgentRuntimeService:
    """组装 ``AgentRuntimeService`` 及全部出站端口（进程单例）。"""
    settings = get_settings()
    return AgentRuntimeService(
        retrieval_gateway=_retrieval_gateway(),
        llm_gateway=_llm_gateway(),
        session_store=_session_store(),
        event_publisher=DefaultSseEventPublisher(),
        session_ttl_seconds=settings.AGENT_SESSION_TTL_SECONDS,
    )


def get_agent_runtime_service() -> AgentRuntimeService:
    """供路由与 gRPC 生命周期共用的 ``AgentRuntimeService`` 单例。"""
    return _agent_runtime_service()

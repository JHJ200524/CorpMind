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
    verify_internal_token(request, settings)
    context = build_request_context(request, settings)
    request.state.request_context = context
    return context


@lru_cache
def _session_store() -> SessionStore:
    settings = get_settings()
    if settings.AGENT_SESSION_STORE.lower() == "redis":
        return RedisSessionStore.from_url(
            redis_url=settings.REDIS_URL,
            ttl_seconds=settings.AGENT_SESSION_TTL_SECONDS,
        )
    return InMemorySessionStore()


@lru_cache
def _retrieval_gateway() -> RetrievalGateway:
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
    settings = get_settings()
    if settings.LLM_ROUTER_BASE_URL.strip().lower() == "stub":
        return StubLlmRouterGateway()
    return HttpLlmRouterGateway(
        base_url=settings.LLM_ROUTER_BASE_URL,
        timeout_seconds=settings.LLM_ROUTER_TIMEOUT_SECONDS,
        internal_api_token=settings.INTERNAL_API_TOKEN,
        model=settings.LLM_ROUTER_CHAT_MODEL,
    )


@lru_cache
def _agent_runtime_service() -> AgentRuntimeService:
    settings = get_settings()
    return AgentRuntimeService(
        retrieval_gateway=_retrieval_gateway(),
        llm_gateway=_llm_gateway(),
        session_store=_session_store(),
        event_publisher=DefaultSseEventPublisher(),
        session_ttl_seconds=settings.AGENT_SESSION_TTL_SECONDS,
    )


def get_agent_runtime_service() -> AgentRuntimeService:
    return _agent_runtime_service()

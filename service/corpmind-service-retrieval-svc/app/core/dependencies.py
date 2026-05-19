"""FastAPI 依赖：请求上下文与 ``RetrievalService`` 单例。"""

from functools import lru_cache

from fastapi import Depends, Request

from app.application.service import RetrievalService
from app.core.config import Settings, get_settings
from app.core.headers import build_request_context, verify_internal_token
from app.core.trace import RequestContext
from app.infrastructure.clients import build_rerank_client, build_rewrite_client
from app.infrastructure.retrievers import build_keyword_retriever, build_vector_retriever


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
def _retrieval_service() -> RetrievalService:
    """按配置组装检索服务（进程单例）。"""
    settings = get_settings()
    return RetrievalService(
        vector_retriever=build_vector_retriever(settings),
        keyword_retriever=build_keyword_retriever(settings),
        rewrite_client=build_rewrite_client(settings),
        rerank_client=build_rerank_client(settings),
        settings=settings,
    )


def get_retrieval_service() -> RetrievalService:
    """供路由与健康检查使用的 ``RetrievalService`` 单例。"""
    return _retrieval_service()

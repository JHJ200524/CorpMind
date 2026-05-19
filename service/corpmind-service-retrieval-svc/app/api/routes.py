"""Retrieval-Svc 对外 REST 路由。

提供混合检索、纯向量、纯关键词三种入口，路径与 OpenAPI 对齐；
依赖 ``get_request_context`` 完成内网 Token 与 ``X-Domain-Id`` 校验。
"""

from fastapi import APIRouter, Depends

from app.application.service import RetrievalService
from app.contracts.schemas import RetrievalRequest, RetrievalResponse
from app.core.dependencies import get_request_context, get_retrieval_service
from app.core.trace import RequestContext

router = APIRouter()


@router.post("/api/v1/retrieval/search", response_model=RetrievalResponse, tags=["retrieval"])
async def search(
    payload: RetrievalRequest,
    context: RequestContext = Depends(get_request_context),
    service: RetrievalService = Depends(get_retrieval_service),
) -> RetrievalResponse:
    """混合检索：向量 + 关键词 RRF 融合，可选改写与重排。"""
    return service.search(payload, context, mode=payload.retrieval_type)


@router.post("/api/v1/retrieval/vector-search", response_model=RetrievalResponse, tags=["retrieval"])
async def vector_search(
    payload: RetrievalRequest,
    context: RequestContext = Depends(get_request_context),
    service: RetrievalService = Depends(get_retrieval_service),
) -> RetrievalResponse:
    """仅向量召回，不做 RRF 融合。"""
    return service.search(payload, context, mode="vector_only")


@router.post("/api/v1/retrieval/keyword-search", response_model=RetrievalResponse, tags=["retrieval"])
async def keyword_search(
    payload: RetrievalRequest,
    context: RequestContext = Depends(get_request_context),
    service: RetrievalService = Depends(get_retrieval_service),
) -> RetrievalResponse:
    """仅 BM25 关键词召回。"""
    return service.search(payload, context, mode="keyword_only")

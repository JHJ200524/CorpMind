"""LLM-Router 对外 REST 路由（OpenAI 兼容形态 + 改写/重排）。"""

import json
from collections.abc import Iterator

from fastapi import APIRouter, Depends
from fastapi.responses import StreamingResponse

from app.application.service import LlmRouterService
from app.contracts.schemas import (
    LLMChatRequest,
    LLMChatResponse,
    LLMChatStreamChunk,
    LLMEmbeddingRequest,
    LLMEmbeddingResponse,
    LLMModelCatalogResponse,
    RewriteRequest,
    RewriteResponse,
    RerankRequest,
    RerankResponse,
)
from app.core.errors import ServiceError
from app.core.dependencies import get_request_context, get_router_service
from app.core.health import health_payload
from app.core.trace import RequestContext

router = APIRouter()


@router.post("/api/v1/llm/chat/completions", response_model=None, tags=["llm"])
async def chat_completions(
    payload: LLMChatRequest,
    context: RequestContext = Depends(get_request_context),
    service: LlmRouterService = Depends(get_router_service),
) -> LLMChatResponse | StreamingResponse:
    """Chat Completions：``stream=true`` 时返回 SSE，否则 JSON。"""
    if payload.stream:
        return StreamingResponse(
            _openai_sse_stream(service.stream_chat(payload, context)),
            media_type="text/event-stream",
        )
    return service.chat(payload, context)


@router.post("/api/v1/llm/embeddings", response_model=LLMEmbeddingResponse, tags=["llm"])
async def embeddings(
    payload: LLMEmbeddingRequest,
    context: RequestContext = Depends(get_request_context),
    service: LlmRouterService = Depends(get_router_service),
) -> LLMEmbeddingResponse:
    """文本 Embedding。"""
    return service.embeddings(payload, context)


@router.post("/api/v1/llm/rewrite", response_model=RewriteResponse, tags=["llm"])
async def rewrite(
    payload: RewriteRequest,
    context: RequestContext = Depends(get_request_context),
    service: LlmRouterService = Depends(get_router_service),
) -> RewriteResponse:
    """查询改写（供 Retrieval-Svc 调用）。"""
    return service.rewrite(payload, context)


@router.post("/api/v1/llm/rerank", response_model=RerankResponse, tags=["llm"])
async def rerank(
    payload: RerankRequest,
    context: RequestContext = Depends(get_request_context),
    service: LlmRouterService = Depends(get_router_service),
) -> RerankResponse:
    """文档块重排。"""
    return service.rerank(payload, context)


@router.get("/api/v1/llm/models", response_model=LLMModelCatalogResponse, tags=["llm"])
async def models(
    context: RequestContext = Depends(get_request_context),
    service: LlmRouterService = Depends(get_router_service),
) -> LLMModelCatalogResponse:
    """模型目录。"""
    return service.models(context)


@router.get("/api/v1/llm/health", tags=["llm"])
async def llm_health(service: LlmRouterService = Depends(get_router_service)) -> dict[str, object]:
    """LLM 子系统健康（各 Provider）。"""
    return health_payload(service=service.settings.APP_NAME, checks=service.health())


def _openai_sse_stream(chunks: Iterator[LLMChatStreamChunk]):
    """将 ``LLMChatStreamChunk`` 编码为 OpenAI 风格 ``data: {...}\\n\\n`` 字节流。"""
    try:
        for chunk in chunks:
            yield f"data: {chunk.model_dump_json(exclude_none=True)}\n\n".encode("utf-8")
        yield b"data: [DONE]\n\n"
    except ServiceError as exc:
        payload = {
            "error": {
                "code": exc.code,
                "message": exc.message,
                "details": exc.details,
            }
        }
        yield f"data: {json.dumps(payload, ensure_ascii=False)}\n\n".encode("utf-8")
        yield b"data: [DONE]\n\n"

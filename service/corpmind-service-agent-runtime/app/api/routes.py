"""Agent Runtime 对外 REST 路由。

路径前缀与 OpenAPI 对齐，由 Chat-BFF 或内网直连；所有写操作依赖
``get_request_context`` 完成内部 Token 与租户头校验。
"""

from fastapi import APIRouter, Depends, Response
from fastapi.responses import StreamingResponse

from app.application.service import AgentRuntimeService
from app.contracts.schemas import AgentSession, ChatRequest, ChatResponse
from app.core.dependencies import get_agent_runtime_service, get_request_context
from app.core.trace import RequestContext

# 无 prefix：路径与 OpenAPI 完整路径一致（/api/v1/...）
router = APIRouter()


@router.post("/api/v1/chat", tags=["chat"])
async def chat_stream(
    payload: ChatRequest,
    context: RequestContext = Depends(get_request_context),
    service: AgentRuntimeService = Depends(get_agent_runtime_service),
) -> StreamingResponse:
    """流式问答（SSE）。

    按事件序列输出检索进度、引用、Token 片段与最终 ``done`` / ``error``。
    """
    return StreamingResponse(service.stream_chat(payload, context), media_type="text/event-stream")


@router.post("/api/v1/chat/completions", response_model=ChatResponse, tags=["chat"])
async def chat_completions(
    payload: ChatRequest,
    context: RequestContext = Depends(get_request_context),
    service: AgentRuntimeService = Depends(get_agent_runtime_service),
) -> ChatResponse:
    """同步问答：一次返回完整 ``ChatResponse``（无 SSE）。"""
    return service.complete_chat(payload, context)


@router.get("/api/v1/chat/sessions/{session_id}", response_model=AgentSession, tags=["chat"])
async def get_session(
    session_id: str,
    context: RequestContext = Depends(get_request_context),
    service: AgentRuntimeService = Depends(get_agent_runtime_service),
) -> AgentSession:
    """按 ``session_id`` 读取会话快照（租户隔离由 ``domain_id`` 保证）。"""
    return service.get_session(session_id, context)


@router.delete("/api/v1/chat/sessions/{session_id}", status_code=204, tags=["chat"])
async def delete_session(
    session_id: str,
    context: RequestContext = Depends(get_request_context),
    service: AgentRuntimeService = Depends(get_agent_runtime_service),
) -> Response:
    """删除会话状态（幂等：不存在时由应用层抛 ``NOT_FOUND``）。"""
    service.delete_session(session_id, context)
    return Response(status_code=204)

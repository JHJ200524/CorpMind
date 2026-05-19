from fastapi import APIRouter, Depends, Response
from fastapi.responses import StreamingResponse

from app.application.service import AgentRuntimeService
from app.contracts.schemas import AgentSession, ChatRequest, ChatResponse
from app.core.dependencies import get_agent_runtime_service, get_request_context
from app.core.trace import RequestContext

router = APIRouter()


@router.post("/api/v1/chat", tags=["chat"])
async def chat_stream(
    payload: ChatRequest,
    context: RequestContext = Depends(get_request_context),
    service: AgentRuntimeService = Depends(get_agent_runtime_service),
) -> StreamingResponse:
    return StreamingResponse(service.stream_chat(payload, context), media_type="text/event-stream")


@router.post("/api/v1/chat/completions", response_model=ChatResponse, tags=["chat"])
async def chat_completions(
    payload: ChatRequest,
    context: RequestContext = Depends(get_request_context),
    service: AgentRuntimeService = Depends(get_agent_runtime_service),
) -> ChatResponse:
    return service.complete_chat(payload, context)


@router.get("/api/v1/chat/sessions/{session_id}", response_model=AgentSession, tags=["chat"])
async def get_session(
    session_id: str,
    context: RequestContext = Depends(get_request_context),
    service: AgentRuntimeService = Depends(get_agent_runtime_service),
) -> AgentSession:
    return service.get_session(session_id, context)


@router.delete("/api/v1/chat/sessions/{session_id}", status_code=204, tags=["chat"])
async def delete_session(
    session_id: str,
    context: RequestContext = Depends(get_request_context),
    service: AgentRuntimeService = Depends(get_agent_runtime_service),
) -> Response:
    service.delete_session(session_id, context)
    return Response(status_code=204)

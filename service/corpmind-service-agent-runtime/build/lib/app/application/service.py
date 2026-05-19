import json
import re
from datetime import UTC, datetime
from time import perf_counter
from uuid import uuid4

from app.contracts.schemas import (
    AgentSession,
    ChatRequest,
    ChatResponse,
    Citation,
    SseEnvelope,
    SseEventType,
    TokenUsage,
)
from app.core.errors import ErrorCode, ServiceError
from app.core.trace import RequestContext
from app.domain.ports import LlmRouterGateway, RetrievalGateway, SessionStore, SseEventPublisher


class AgentRuntimeService:
    def __init__(
        self,
        *,
        retrieval_gateway: RetrievalGateway,
        llm_gateway: LlmRouterGateway,
        session_store: SessionStore,
        event_publisher: SseEventPublisher,
        session_ttl_seconds: int,
    ) -> None:
        self.retrieval_gateway = retrieval_gateway
        self.llm_gateway = llm_gateway
        self.session_store = session_store
        self.event_publisher = event_publisher
        self.session_ttl_seconds = session_ttl_seconds

    def _resolve_session_identity(self, payload: ChatRequest) -> tuple[str, str | None]:
        if payload.session_id is not None:
            return str(payload.session_id), payload.conversation_id
        if payload.conversation_id:
            return payload.conversation_id, payload.conversation_id
        raise ServiceError(
            code=ErrorCode.VALIDATION_ERROR,
            message="conversation_id or session_id must be provided by chat-bff",
            status_code=400,
            details={"field": "conversation_id"},
        )

    def _store_session(
        self,
        *,
        session_id: str,
        conversation_id: str | None,
        payload: ChatRequest,
        context: RequestContext,
    ) -> AgentSession:
        session = AgentSession(
            session_id=session_id,
            conversation_id=conversation_id,
            kb_id=str(payload.kb_id),
            user_id=context.user_id or "system",
            langgraph_state=json.dumps(
                {
                    "last_query": payload.query,
                    "domain_id": context.domain_id,
                    "turn_id": payload.turn_id,
                    "metadata": payload.metadata,
                }
            ),
            ttl_seconds=self.session_ttl_seconds,
            created_at=datetime.now(UTC),
            turn_id=payload.turn_id,
        )
        self.session_store.put(session, context)
        return session

    def complete_chat(self, payload: ChatRequest, context: RequestContext) -> ChatResponse:
        started = perf_counter()
        session_id, conversation_id = self._resolve_session_identity(payload)
        retrieval_response = self.retrieval_gateway.search(payload, context)
        citations = [Citation.from_chunk(chunk) for chunk in retrieval_response.results]
        llm_result = self.llm_gateway.complete(payload, citations, context)
        self._store_session(
            session_id=session_id,
            conversation_id=conversation_id,
            payload=payload,
            context=context,
        )
        return ChatResponse(
            conversation_id=conversation_id,
            session_id=_optional_int(payload.session_id or session_id),
            turn_id=payload.turn_id,
            message_id=_message_id(payload),
            answer=llm_result.answer,
            citations=citations,
            token_count=TokenUsage(input=llm_result.usage.input, output=llm_result.usage.output),
            latency_ms=int((perf_counter() - started) * 1000),
            model=llm_result.model,
            finish_reason=llm_result.finish_reason,
            trace_id=context.trace_id,
        )

    def stream_chat(self, payload: ChatRequest, context: RequestContext):
        for envelope in self.stream_chat_events(payload, context):
            yield self.event_publisher.publish(envelope)

    def stream_chat_events(self, payload: ChatRequest, context: RequestContext):
        started = perf_counter()
        session_id, conversation_id = self._resolve_session_identity(payload)
        sequence = 0

        def emit(event_type: SseEventType, data: dict[str, object]) -> SseEnvelope:
            nonlocal sequence
            envelope = self._event(
                event_type,
                session_id=session_id,
                conversation_id=conversation_id,
                context=context,
                sequence=sequence,
                data=data,
            )
            sequence += 1
            return envelope

        try:
            yield emit(
                SseEventType.START,
                {
                    "message": "accepted",
                    "query_length": len(payload.query),
                    "turn_id": payload.turn_id,
                },
            )
            yield emit(
                SseEventType.RETRIEVAL_START,
                {
                    "top_k": payload.top_k,
                    "threshold": payload.retrieval_threshold,
                },
            )

            retrieval_response = self.retrieval_gateway.search(payload, context)
            yield emit(
                SseEventType.RETRIEVAL_DONE,
                {
                    "hits": len(retrieval_response.results),
                    "latency_ms": retrieval_response.latency_ms,
                    "warnings": retrieval_response.warnings,
                },
            )

            citations = [Citation.from_chunk(chunk) for chunk in retrieval_response.results]
            for citation in citations:
                yield emit(SseEventType.CITATION, citation.model_dump(mode="json"))

            llm_result = self.llm_gateway.complete(payload, citations, context)
            for index, token in enumerate(_tokenize_answer(llm_result.answer)):
                yield emit(
                    SseEventType.TOKEN,
                    {
                        "text": token,
                        "index": index,
                    },
                )

            self._store_session(
                session_id=session_id,
                conversation_id=conversation_id,
                payload=payload,
                context=context,
            )
            response = ChatResponse(
                conversation_id=conversation_id,
                session_id=_optional_int(payload.session_id or session_id),
                turn_id=payload.turn_id,
                message_id=_message_id(payload),
                answer=llm_result.answer,
                citations=citations,
                token_count=TokenUsage(input=llm_result.usage.input, output=llm_result.usage.output),
                latency_ms=int((perf_counter() - started) * 1000),
                model=llm_result.model,
                finish_reason=llm_result.finish_reason,
                trace_id=context.trace_id,
            )
            yield emit(SseEventType.DONE, response.model_dump(mode="json"))
        except ServiceError as exc:
            yield emit(
                SseEventType.ERROR,
                {
                    "code": exc.code,
                    "message": exc.message,
                    "retryable": exc.retryable,
                    "details": exc.details,
                },
            )
        except Exception as exc:  # pragma: no cover - defensive fallback
            service_error = ServiceError(
                code=ErrorCode.INTERNAL_ERROR,
                message="unexpected agent runtime error",
                status_code=500,
                details={"error": str(exc)},
            )
            yield emit(
                SseEventType.ERROR,
                {
                    "code": service_error.code,
                    "message": service_error.message,
                    "retryable": service_error.retryable,
                    "details": service_error.details,
                },
            )

    def _event(
        self,
        event_type: SseEventType,
        *,
        session_id: str,
        conversation_id: str | None,
        context: RequestContext,
        sequence: int,
        data: dict[str, object],
    ) -> SseEnvelope:
        return SseEnvelope(
            type=event_type,
            trace_id=context.trace_id,
            session_id=session_id,
            conversation_id=conversation_id,
            sequence=sequence,
            timestamp=datetime.now(UTC),
            data=data,
        )

    def get_session(self, session_id: str, context: RequestContext) -> AgentSession:
        return self.session_store.get(session_id, context)

    def delete_session(self, session_id: str, context: RequestContext) -> None:
        self.session_store.delete(session_id, context)


def _message_id(payload: ChatRequest) -> str:
    if payload.turn_id is not None:
        return str(payload.turn_id)
    return str(uuid4())


def _optional_int(value: str | int | None) -> int | None:
    if value is None:
        return None
    try:
        return int(value)
    except (TypeError, ValueError):
        return None


def _tokenize_answer(answer: str) -> list[str]:
    parts = re.findall(r"\S+\s*|\n", answer)
    return parts or [answer]

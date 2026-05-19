from fastapi.testclient import TestClient

from app.application.service import AgentRuntimeService
from app.contracts.schemas import ChatRequest, LlmStreamChunk, TokenUsage
from app.core.errors import ErrorCode, ServiceError
from app.core.trace import RequestContext
from app.infrastructure.gateways import StubRetrievalGateway
from app.infrastructure.session_store import InMemorySessionStore
from app.infrastructure.sse import DefaultSseEventPublisher
from app.main import app


def _headers(domain_id: str = "domain-a") -> dict[str, str]:
    return {
        "Authorization": "Bearer internal-dev-token",
        "X-Domain-Id": domain_id,
        "X-Trace-Id": "trace-a",
        "X-Request-Id": "request-a",
        "X-User-Id": "101",
    }


def _payload() -> dict[str, object]:
    return {
        "query": "where is the handbook",
        "kb_id": "11",
        "conversation_id": "conversation-123",
        "stream": True,
    }


def test_sse_events_follow_expected_order_and_done_once() -> None:
    client = TestClient(app)
    response = client.post("/api/v1/chat", headers=_headers(), json=_payload())
    body = response.text.strip().split("\n\n")

    event_names = [line.split(": ", 1)[1] for chunk in body for line in chunk.splitlines() if line.startswith("event: ")]

    assert response.status_code == 200
    assert event_names[:3] == ["start", "retrieval_start", "retrieval_done"]
    assert event_names.count("done") == 1
    assert "error" not in event_names


def test_conversation_id_is_required_when_session_id_is_missing() -> None:
    client = TestClient(app)
    response = client.post(
        "/api/v1/chat/completions",
        headers=_headers(),
        json={"query": "hello", "kb_id": "11"},
    )

    assert response.status_code == 400
    assert response.json()["code"] == "VALIDATION_ERROR"


def test_session_store_keys_include_domain_id_boundary() -> None:
    store = InMemorySessionStore()
    assert store._key("session-1", type("Ctx", (), {"domain_id": "domain-a"})()) == "domain-a:session-1"


def test_stream_chat_emits_error_once_and_no_done_after_failure() -> None:
    service = AgentRuntimeService(
        retrieval_gateway=StubRetrievalGateway(),
        llm_gateway=FailingLlmGateway(),
        session_store=InMemorySessionStore(),
        event_publisher=DefaultSseEventPublisher(),
        session_ttl_seconds=3600,
    )
    context = RequestContext(
        domain_id="domain-a",
        user_id="101",
        trace_id="trace-a",
        request_id="request-a",
        headers={},
    )

    events = list(service.stream_chat_events(ChatRequest(query="hello", kb_id="11", conversation_id="conv-1"), context))

    assert [event.type for event in events][-1] == "error"
    assert [event.type for event in events].count("error") == 1
    assert "done" not in [event.type for event in events]


def test_stream_chat_uses_gateway_stream_tokens() -> None:
    service = AgentRuntimeService(
        retrieval_gateway=StubRetrievalGateway(),
        llm_gateway=StreamingLlmGateway(),
        session_store=InMemorySessionStore(),
        event_publisher=DefaultSseEventPublisher(),
        session_ttl_seconds=3600,
    )
    context = RequestContext(
        domain_id="domain-a",
        user_id="101",
        trace_id="trace-a",
        request_id="request-a",
        headers={},
    )

    events = list(service.stream_chat_events(ChatRequest(query="hello", kb_id="11", conversation_id="conv-1"), context))
    token_events = [event for event in events if event.type == "token"]
    done = [event for event in events if event.type == "done"]

    assert [event.data["text"] for event in token_events] == ["hello ", "stream"]
    assert len(done) == 1
    assert done[0].data["answer"] == "hello stream"


class FailingLlmGateway:
    def complete(self, payload, citations, context):
        raise ServiceError(
            code=ErrorCode.UPSTREAM_TIMEOUT,
            message="llm timeout",
            status_code=504,
            details={"service": "llm-router"},
        )

    def stream_complete(self, payload, citations, context):
        raise ServiceError(
            code=ErrorCode.UPSTREAM_TIMEOUT,
            message="llm timeout",
            status_code=504,
            details={"service": "llm-router"},
        )
        yield


class StreamingLlmGateway:
    def complete(self, payload, citations, context):
        raise AssertionError("stream path must not call complete")

    def stream_complete(self, payload, citations, context):
        yield LlmStreamChunk(text="hello ", provider="openai", model="gpt-test")
        yield LlmStreamChunk(text="stream", provider="openai", model="gpt-test")
        yield LlmStreamChunk(
            provider="openai",
            model="gpt-test",
            finish_reason="stop",
            usage=TokenUsage(input=3, output=2),
        )

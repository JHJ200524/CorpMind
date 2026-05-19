import asyncio

import httpx

from app.application.service import AgentRuntimeService
from app.contracts.schemas import AgentSession, ChatRequest
from app.core.config import Settings
from app.core.errors import ErrorCode, ServiceError
from app.core.trace import RequestContext
from app.infrastructure.gateways import HttpLlmRouterGateway, HttpRetrievalGateway, StubLlmRouterGateway, StubRetrievalGateway
from app.infrastructure.grpc_server import GrpcServerManager, _context_from_metadata
from app.infrastructure.session_store import InMemorySessionStore, RedisSessionStore
from app.infrastructure.sse import DefaultSseEventPublisher


def test_http_retrieval_gateway_maps_headers_and_body() -> None:
    client = RecordingHttpClient(
        FakeResponse(
            200,
            {
                "query": "where is the handbook",
                "rewritten_query": "where is the handbook",
                "results": [
                    {
                        "chunk_id": "chunk-1",
                        "doc_id": "doc-1",
                        "doc_name": "CorpMind Handbook",
                        "kb_id": "11",
                        "text": "handbook text",
                        "page_number": 1,
                        "chunk_index": 0,
                        "final_score": 0.9,
                    }
                ],
                "fusion_method": "RRF",
                "latency_ms": 8,
            },
        )
    )
    gateway = HttpRetrievalGateway(
        base_url="http://retrieval",
        timeout_seconds=5.0,
        internal_api_token="internal-dev-token",
        http_client=client,
    )

    response = gateway.search(
        ChatRequest(query="where is the handbook", kb_id="11", conversation_id="conv-1"),
        _context(),
    )

    assert response.fusion_method == "RRF"
    assert client.requests[0]["path"] == "/api/v1/retrieval/search"
    assert client.requests[0]["headers"]["X-Domain-Id"] == "domain-a"
    assert client.requests[0]["json"]["kb_ids"] == ["11"]


def test_http_llm_gateway_maps_response() -> None:
    client = RecordingHttpClient(
        FakeResponse(
            200,
            {
                "model": "qwen2:7b",
                "provider": "ollama",
                "choices": [
                    {
                        "index": 0,
                        "message": {"role": "assistant", "content": "answer body"},
                        "finish_reason": "stop",
                    }
                ],
                "usage": {
                    "prompt_tokens": 11,
                    "completion_tokens": 7,
                    "total_tokens": 18,
                },
            },
        )
    )
    gateway = HttpLlmRouterGateway(
        base_url="http://llm",
        timeout_seconds=10.0,
        internal_api_token="internal-dev-token",
        model="qwen2:7b",
        http_client=client,
    )

    result = gateway.complete(ChatRequest(query="hello", kb_id="11"), [], _context())

    assert result.answer == "answer body"
    assert result.model == "qwen2:7b"
    assert client.requests[0]["path"] == "/api/v1/llm/chat/completions"


def test_http_llm_gateway_streams_openai_compatible_chunks() -> None:
    client = StreamingHttpClient(
        [
            'data: {"id":"cmpl-1","model":"qwen2:7b","provider":"ollama","choices":[{"index":0,"delta":{"content":"hello "}}]}',
            'data: {"id":"cmpl-1","model":"qwen2:7b","provider":"ollama","choices":[{"index":0,"delta":{"content":"world"},"finish_reason":"stop"}]}',
            "data: [DONE]",
        ]
    )
    gateway = HttpLlmRouterGateway(
        base_url="http://llm",
        timeout_seconds=10.0,
        internal_api_token="internal-dev-token",
        model="qwen2:7b",
        http_client=client,
    )

    chunks = list(gateway.stream_complete(ChatRequest(query="hello", kb_id="11"), [], _context()))

    assert [chunk.text for chunk in chunks] == ["hello ", "world"]
    assert chunks[-1].finish_reason == "stop"
    assert client.requests[0]["json"]["stream"] is True


def test_http_gateway_timeout_maps_to_service_error() -> None:
    gateway = HttpRetrievalGateway(
        base_url="http://retrieval",
        timeout_seconds=5.0,
        internal_api_token="internal-dev-token",
        http_client=TimeoutHttpClient(),
    )

    try:
        gateway.search(ChatRequest(query="hello", kb_id="11", conversation_id="conv-1"), _context())
        assert False, "expected ServiceError"
    except ServiceError as exc:
        assert exc.code == ErrorCode.UPSTREAM_TIMEOUT


def test_redis_session_store_uses_domain_scoped_key_and_ttl() -> None:
    redis_client = FakeRedis()
    store = RedisSessionStore(redis_client=redis_client, ttl_seconds=3600)
    session = AgentSession(
        session_id="123",
        conversation_id="conv-1",
        kb_id="11",
        user_id="101",
        langgraph_state="{}",
        ttl_seconds=3600,
        created_at=_context_created_at(),
    )

    store.put(session, _context())
    loaded = store.get("123", _context())
    store.delete("123", _context())

    assert redis_client.last_setex[0] == "agent-runtime:domain-a:123"
    assert redis_client.last_setex[1] == 3600
    assert loaded.session_id == "123"
    assert redis_client.deleted == ["agent-runtime:domain-a:123"]


def test_grpc_server_manager_degrades_when_dependency_is_missing() -> None:
    manager = GrpcServerManager(
        service=AgentRuntimeService(
            retrieval_gateway=StubRetrievalGateway(),
            llm_gateway=StubLlmRouterGateway(),
            session_store=InMemorySessionStore(),
            event_publisher=DefaultSseEventPublisher(),
            session_ttl_seconds=3600,
        ),
        settings=Settings(),
    )

    asyncio.run(manager.start())

    assert manager.state.status in {"running", "missing_dependency"}


def test_context_from_metadata_requires_domain_id() -> None:
    try:
        _context_from_metadata(FakeGrpcContext([]))
        assert False, "expected ServiceError"
    except ServiceError as exc:
        assert exc.code == ErrorCode.VALIDATION_ERROR


def _context() -> RequestContext:
    return RequestContext(
        domain_id="domain-a",
        user_id="101",
        trace_id="trace-a",
        request_id="request-a",
        headers={},
    )


def _context_created_at():
    from datetime import UTC, datetime

    return datetime.now(UTC)


class FakeResponse:
    def __init__(self, status_code: int, payload: dict[str, object]) -> None:
        self.status_code = status_code
        self._payload = payload

    def json(self) -> dict[str, object]:
        return self._payload


class RecordingHttpClient:
    def __init__(self, response: FakeResponse) -> None:
        self.response = response
        self.requests: list[dict[str, object]] = []

    def post(self, path: str, *, headers: dict[str, str], json: dict[str, object]):
        self.requests.append({"path": path, "headers": headers, "json": json})
        return self.response


class StreamingHttpClient:
    def __init__(self, lines: list[str], status_code: int = 200) -> None:
        self.lines = lines
        self.status_code = status_code
        self.requests: list[dict[str, object]] = []

    def stream(self, method: str, path: str, *, headers: dict[str, str], json: dict[str, object], timeout=None):
        self.requests.append({"method": method, "path": path, "headers": headers, "json": json, "timeout": timeout})
        return FakeStreamResponse(self.lines, self.status_code)


class FakeStreamResponse:
    def __init__(self, lines: list[str], status_code: int) -> None:
        self.lines = lines
        self.status_code = status_code

    def __enter__(self):
        return self

    def __exit__(self, exc_type, exc, tb):
        return False

    def iter_lines(self):
        return iter(self.lines)


class TimeoutHttpClient:
    def post(self, path: str, *, headers: dict[str, str], json: dict[str, object]):
        raise httpx.TimeoutException("timeout")


class FakeRedis:
    def __init__(self) -> None:
        self.store: dict[str, str] = {}
        self.last_setex: tuple[str, int, str] | None = None
        self.deleted: list[str] = []

    def setex(self, name: str, time: int, value: str) -> None:
        self.store[name] = value
        self.last_setex = (name, time, value)

    def get(self, name: str) -> str | None:
        return self.store.get(name)

    def delete(self, name: str) -> int:
        self.deleted.append(name)
        self.store.pop(name, None)
        return 1


class FakeGrpcMetadata:
    def __init__(self, key: str, value: str) -> None:
        self.key = key
        self.value = value


class FakeGrpcContext:
    def __init__(self, metadata: list[tuple[str, str]]) -> None:
        self._metadata = [FakeGrpcMetadata(key, value) for key, value in metadata]

    def invocation_metadata(self):
        return self._metadata

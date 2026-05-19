from fastapi.testclient import TestClient
import httpx

from app.contracts.schemas import LLMChatRequest
from app.core.errors import ErrorCode, ServiceError
from app.core.trace import RequestContext
from app.infrastructure.providers import OpenAICompatibleProvider
from app.main import app


def _headers() -> dict[str, str]:
    return {
        "Authorization": "Bearer internal-dev-token",
        "X-Domain-Id": "domain-a",
        "X-Trace-Id": "trace-a",
        "X-Request-Id": "request-a",
    }


def test_route_hint_overrides_default_provider() -> None:
    client = TestClient(app)
    response = client.post(
        "/api/v1/llm/chat/completions",
        headers=_headers(),
        json={
            "model": "qwen2:7b",
            "route_hint": "ollama",
            "messages": [{"role": "user", "content": "hello"}],
        },
    )

    assert response.status_code == 200
    payload = response.json()
    assert payload["provider"] == "ollama"


def test_chat_completions_streams_openai_compatible_sse() -> None:
    client = TestClient(app)
    with client.stream(
        "POST",
        "/api/v1/llm/chat/completions",
        headers=_headers(),
        json={
            "model": "qwen2:7b",
            "route_hint": "ollama",
            "stream": True,
            "messages": [{"role": "user", "content": "hello"}],
        },
    ) as response:
        body = response.read().decode("utf-8")

    assert response.status_code == 200
    assert "data: {" in body
    assert "chat.completion.chunk" in body
    assert "data: [DONE]" in body


def test_rewrite_and_rerank_contracts_are_stable() -> None:
    client = TestClient(app)

    rewrite_response = client.post(
        "/api/v1/llm/rewrite",
        headers=_headers(),
        json={"query": "  what is   CorpMind  "},
    )
    assert rewrite_response.status_code == 200
    assert rewrite_response.json()["rewritten_query"] == "what is CorpMind?"

    rerank_response = client.post(
        "/api/v1/llm/rerank",
        headers=_headers(),
        json={
            "query": "corp knowledge",
            "candidates": [
                {"chunk_id": "c1", "text": "knowledge graph for corp"},
                {"chunk_id": "c2", "text": "weather report"},
            ],
        },
    )
    assert rerank_response.status_code == 200
    assert rerank_response.json()["results"][0]["chunk_id"] == "c1"


def test_error_response_uses_uniform_shape() -> None:
    client = TestClient(app)
    response = client.post(
        "/api/v1/llm/embeddings",
        headers={"Authorization": "Bearer wrong", "X-Domain-Id": "domain-a"},
        json={"model": "bge-m3", "input": "hello"},
    )

    assert response.status_code == 401
    payload = response.json()
    assert payload["code"] == "UNAUTHORIZED"
    assert "trace_id" in payload
    assert isinstance(payload["details"], dict)


def test_openai_compatible_provider_maps_chat_request_and_response() -> None:
    client = RecordingHttpClient(
        FakeResponse(
            200,
            {
                "id": "cmpl-1",
                "model": "gpt-test",
                "choices": [{"index": 0, "message": {"content": "answer"}, "finish_reason": "stop"}],
                "usage": {"prompt_tokens": 3, "completion_tokens": 2, "total_tokens": 5},
            },
        )
    )
    provider = OpenAICompatibleProvider(
        provider_name="openai",
        base_url="https://api.example.test/v1",
        api_key="secret",
        chat_model="gpt-test",
        embedding_model="embed-test",
        timeout_seconds=10,
        stream_timeout_seconds=30,
        http_client=client,
    )

    result = provider.chat(_chat_request(), _context())

    assert result.choices[0].message.content == "answer"
    assert client.requests[0]["path"] == "/chat/completions"
    assert client.requests[0]["json"]["stream"] is False
    assert client.requests[0]["headers"]["Authorization"] == "Bearer secret"


def test_openai_compatible_provider_parses_stream_chunks() -> None:
    client = StreamingHttpClient(
        [
            'data: {"id":"cmpl-1","model":"gpt-test","choices":[{"index":0,"delta":{"content":"hello "}}]}',
            'data: {"id":"cmpl-1","model":"gpt-test","choices":[{"index":0,"delta":{"content":"world"},"finish_reason":"stop"}]}',
            "data: [DONE]",
        ]
    )
    provider = OpenAICompatibleProvider(
        provider_name="openai",
        base_url="https://api.example.test/v1",
        api_key="secret",
        chat_model="gpt-test",
        embedding_model="embed-test",
        timeout_seconds=10,
        stream_timeout_seconds=30,
        http_client=client,
    )

    chunks = list(provider.stream_chat(_chat_request(stream=True), _context()))

    assert [chunk.choices[0].delta.content for chunk in chunks[:2]] == ["hello ", "world"]
    assert chunks[1].choices[0].finish_reason == "stop"


def test_openai_compatible_provider_timeout_maps_to_service_error() -> None:
    provider = OpenAICompatibleProvider(
        provider_name="openai",
        base_url="https://api.example.test/v1",
        api_key="secret",
        chat_model="gpt-test",
        embedding_model="embed-test",
        timeout_seconds=10,
        stream_timeout_seconds=30,
        http_client=TimeoutHttpClient(),
    )

    try:
        provider.chat(_chat_request(), _context())
        assert False, "expected ServiceError"
    except ServiceError as exc:
        assert exc.code == ErrorCode.UPSTREAM_TIMEOUT


def _chat_request(stream: bool = False) -> LLMChatRequest:
    return LLMChatRequest(
        model="gpt-test",
        messages=[{"role": "user", "content": "hello"}],
        stream=stream,
    )


def _context() -> RequestContext:
    return RequestContext(
        domain_id="domain-a",
        user_id="101",
        trace_id="trace-a",
        request_id="request-a",
        headers={},
    )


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

    def stream(self, method: str, path: str, *, headers: dict[str, str], json: dict[str, object], timeout=None):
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

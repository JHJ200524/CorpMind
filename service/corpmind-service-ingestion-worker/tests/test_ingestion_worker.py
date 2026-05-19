from app.application.service import IngestionWorkerService
from app.contracts.messages import IngestionTaskMessage
from app.contracts.models import FailureCategory, TaskStatus
from app.infrastructure.defaults import (
    DeterministicEmbeddingProvider,
    InMemoryProjectionStore,
    InMemoryTaskStateUpdater,
    InMemoryVectorStore,
    PlainTextParser,
    SlidingWindowChunker,
)
from app.infrastructure.vector_store import QdrantVectorStore


def _message(**overrides: object) -> IngestionTaskMessage:
    payload = {
        "taskId": 1,
        "kbId": 101,
        "documentId": 501,
        "objectKey": "kb-101/handbook.txt",
        "sourceName": "handbook.txt",
        "documentType": "txt",
        "domainId": "domain-a",
        "traceId": "trace-a",
        "chunkStrategy": "fixed",
        "chunkSize": 32,
        "chunkOverlap": 8,
        "tags": ["policy"],
        "uploadedBy": "user-a",
        "version": 1,
    }
    payload.update(overrides)
    return IngestionTaskMessage.model_validate(payload)


class _Response:
    def __init__(self, status_code: int, payload: dict[str, object] | None = None, text: str = "") -> None:
        self.status_code = status_code
        self._payload = payload or {}
        self.text = text

    def json(self) -> dict[str, object]:
        return self._payload


class _HttpClient:
    def __init__(self) -> None:
        self.requests: list[tuple[str, str, dict[str, object] | None]] = []

    def get(self, path: str, headers: dict[str, str]) -> _Response:
        self.requests.append(("GET", path, None))
        return _Response(404)

    def put(
        self,
        path: str,
        headers: dict[str, str],
        json: dict[str, object],
        params: dict[str, str] | None = None,
    ) -> _Response:
        self.requests.append(("PUT", path, json))
        return _Response(200)


def _service():
    projection_store = InMemoryProjectionStore()
    vector_store = InMemoryVectorStore()
    state_updater = InMemoryTaskStateUpdater()
    service = IngestionWorkerService(
        parser=PlainTextParser(),
        chunker=SlidingWindowChunker(),
        embedding_provider=DeterministicEmbeddingProvider(),
        vector_store=vector_store,
        projection_store=projection_store,
        task_state_updater=state_updater,
    )
    return service, projection_store, vector_store, state_updater


def test_chunk_strategy_and_projection_write_work() -> None:
    service, projection_store, vector_store, _ = _service()
    result = service.process(_message())

    assert result.status == TaskStatus.SUCCEEDED
    assert result.chunks_written > 0
    assert len(projection_store.document_chunks_projection) == result.chunks_written
    assert len(vector_store.records) == result.vectors_written


def test_idempotent_consume_does_not_duplicate_writes() -> None:
    service, projection_store, _, _ = _service()
    first = service.process(_message())
    second = service.process(_message())

    assert first.idempotent_replay is False
    assert second.idempotent_replay is True
    assert len(projection_store.document_chunks_projection) == first.chunks_written


def test_failure_is_classified_for_parser_errors() -> None:
    service, _, _, state_updater = _service()
    result = service.process(_message(documentType="xlsx"))

    assert result.status == TaskStatus.FAILED
    assert result.failure_category == FailureCategory.PARSER_FAILURE
    assert state_updater.history[-1][1] == TaskStatus.FAILED


def test_stream_message_accepts_snake_case_contract() -> None:
    message = IngestionTaskMessage.model_validate(
        {
            "task_id": "7",
            "domain_id": "1",
            "kb_id": "11",
            "document_id": "12",
            "source_name": "guide.md",
            "object_key": "domains/1/knowledge-bases/11/guide.md",
            "document_type": "md",
            "trace_id": "trace-7",
            "created_at": "2026-05-19T10:00:00",
        }
    )

    assert message.task_id == 7
    assert message.domain_id == "1"
    assert message.chunk_size == 512
    assert message.chunk_overlap == 64


def test_chunk_overlap_must_be_smaller_than_chunk_size() -> None:
    service, _, _, state_updater = _service()
    result = service.process(_message(chunkSize=8, chunkOverlap=8))

    assert result.status == TaskStatus.FAILED
    assert result.failure_category == FailureCategory.CHUNKING_FAILURE
    assert state_updater.history[-1][1] == TaskStatus.FAILED


def test_qdrant_vector_store_writes_retrieval_payload_shape() -> None:
    client = _HttpClient()
    store = QdrantVectorStore(
        base_url="http://qdrant",
        collection_prefix="corpmind",
        api_key="",
        vector_size=6,
        distance="Cosine",
        timeout_seconds=1,
        http_client=client,  # type: ignore[arg-type]
    )
    chunk = SlidingWindowChunker().chunk("alpha beta gamma", _message(domainId=1))[0]

    store.upsert(_message(domainId=1), [chunk], [[0.1, 0.2, 0.3, 0.4, 0.5, 0.6]])

    assert client.requests[0][1] == "/collections/corpmind_1"
    assert client.requests[1][1] == "/collections/corpmind_1"
    assert client.requests[2][1] == "/collections/corpmind_1/points"
    points = client.requests[2][2]["points"]  # type: ignore[index]
    payload = points[0]["payload"]  # type: ignore[index]
    assert payload["domain_id"] == "1"
    assert payload["kb_id"] == "101"
    assert payload["doc_id"] == "501"
    assert payload["text"] == chunk.content_text

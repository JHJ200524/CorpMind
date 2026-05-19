"""向量与关键词检索实现：内存样本集、Qdrant HTTP、BM25。"""

from __future__ import annotations

import math
from collections import Counter

import httpx

from app.contracts.schemas import RetrievalChunk, RetrievalRequest
from app.core.config import Settings
from app.core.errors import ErrorCode, ServiceError
from app.core.trace import RequestContext
from app.domain.ports import KeywordRetriever, VectorRetriever


DATASET = [
    {
        "chunk_id": "chunk-domain-a-1",
        "doc_id": "doc-a-1",
        "doc_name": "CorpMind Handbook",
        "kb_id": "kb-a",
        "domain_id": "domain-a",
        "text": "CorpMind knowledge handbook for enterprise support teams.",
        "page_number": 1,
        "chunk_index": 0,
        "metadata": {"category": "handbook"},
    },
    {
        "chunk_id": "chunk-domain-a-2",
        "doc_id": "doc-a-2",
        "doc_name": "Retrieval Playbook",
        "kb_id": "kb-a",
        "domain_id": "domain-a",
        "text": "Hybrid retrieval combines vector recall and keyword matching.",
        "page_number": 2,
        "chunk_index": 1,
        "metadata": {"category": "retrieval"},
    },
    {
        "chunk_id": "chunk-domain-b-1",
        "doc_id": "doc-b-1",
        "doc_name": "Other Tenant Notes",
        "kb_id": "kb-b",
        "domain_id": "domain-b",
        "text": "Sensitive tenant content must never leak across domains.",
        "page_number": 1,
        "chunk_index": 0,
        "metadata": {"category": "security"},
    },
]


def _normalize_terms(text: str) -> list[str]:
    """分词并做小写与标点清洗。"""
    return [term.lower().strip(".,!?") for term in text.split() if term.strip(".,!?")]


def _score_overlap(query: str, text: str) -> float:
    query_terms = set(_normalize_terms(query))
    text_terms = set(_normalize_terms(text))
    if not query_terms:
        return 0.0
    return round(len(query_terms & text_terms) / len(query_terms), 4)


def _matches_filters(item: dict[str, object], filters: dict[str, object]) -> bool:
    if not filters:
        return True
    metadata = item.get("metadata", {})
    if not isinstance(metadata, dict):
        metadata = {}
    for key, expected in filters.items():
        actual = metadata.get(key)
        if isinstance(expected, list):
            if actual not in expected:
                return False
        elif actual != expected:
            return False
    return True


def _base_search(payload: RetrievalRequest, context: RequestContext) -> list[dict[str, object]]:
    return [
        item
        for item in DATASET
        if item["domain_id"] == context.domain_id
        and item["kb_id"] in payload.kb_ids
        and _matches_filters(item, payload.filters)
    ]


def _chunk_from_item(item: dict[str, object], *, context: RequestContext, retriever: str) -> RetrievalChunk:
    metadata = dict(item.get("metadata", {}))
    metadata.update({"retriever": retriever, "domain_id": context.domain_id})
    return RetrievalChunk(
        chunk_id=str(item["chunk_id"]),
        doc_id=str(item["doc_id"]),
        doc_name=str(item["doc_name"]),
        kb_id=str(item["kb_id"]),
        text=str(item["text"]),
        page_number=int(item.get("page_number", 1)),
        chunk_index=int(item.get("chunk_index", 0)),
        metadata=metadata,
    )


class InMemoryVectorRetriever(VectorRetriever):
    """基于词重叠的假向量分，按 ``domain_id`` / ``kb_id`` 过滤样本数据。"""

    def search(self, query: str, payload: RetrievalRequest, context: RequestContext) -> list[RetrievalChunk]:
        """内存向量检索（MVP，非真实 embedding）。"""
        candidates = []
        for item in _base_search(payload, context):
            score = _score_overlap(query, str(item["text"])) + 0.1
            chunk = _chunk_from_item(item, context=context, retriever="vector")
            chunk.vector_score = round(score, 4)
            chunk.final_score = chunk.vector_score
            candidates.append(chunk)
        candidates.sort(key=lambda entry: entry.vector_score, reverse=True)
        return candidates[: payload.top_k]

    def health(self) -> str:
        """健康检查：固定返回 memory。"""
        return "memory"


class MemoryBm25KeywordRetriever(KeywordRetriever):
    """内存 BM25 关键词检索。"""

    def search(self, query: str, payload: RetrievalRequest, context: RequestContext) -> list[RetrievalChunk]:
        """对过滤后的文档集计算 BM25 并返回 top_k。"""
        dataset = _base_search(payload, context)
        if not dataset:
            return []

        query_terms = _normalize_terms(query)
        if not query_terms:
            return []

        doc_tokens = [_normalize_terms(str(item["text"])) for item in dataset]
        avg_doc_len = sum(len(tokens) for tokens in doc_tokens) / len(doc_tokens)
        document_frequency = Counter()
        for tokens in doc_tokens:
            document_frequency.update(set(tokens))

        scored: list[RetrievalChunk] = []
        for item, tokens in zip(dataset, doc_tokens, strict=True):
            token_counts = Counter(tokens)
            score = 0.0
            for term in query_terms:
                if term not in token_counts:
                    continue
                doc_count = document_frequency.get(term, 0)
                idf = math.log(1 + ((len(dataset) - doc_count + 0.5) / (doc_count + 0.5)))
                tf = token_counts[term]
                denominator = tf + 1.5 * (1 - 0.75 + 0.75 * (len(tokens) / max(avg_doc_len, 1)))
                score += idf * ((tf * (1.5 + 1)) / denominator)
            chunk = _chunk_from_item(item, context=context, retriever="keyword")
            chunk.bm25_score = round(min(score, 1.0), 4)
            chunk.final_score = chunk.bm25_score
            scored.append(chunk)

        scored.sort(key=lambda entry: entry.bm25_score, reverse=True)
        return scored[: payload.top_k]


class QdrantVectorRetriever(VectorRetriever):
    """通过 Qdrant HTTP API 查询向量集合。"""

    def __init__(
        self,
        *,
        base_url: str,
        collection_prefix: str,
        api_key: str,
        timeout_seconds: float,
        http_client: httpx.Client | None = None,
    ) -> None:
        self.collection_prefix = collection_prefix
        self.api_key = api_key
        self._client = http_client or httpx.Client(base_url=base_url.rstrip("/"), timeout=timeout_seconds)

    def search(self, query: str, payload: RetrievalRequest, context: RequestContext) -> list[RetrievalChunk]:
        collection_name = f"{self.collection_prefix}_{context.domain_id}"
        request_body = {
            "query": _vectorize(query),
            "limit": payload.top_k,
            "with_payload": True,
            "filter": {
                "must": [
                    {"key": "domain_id", "match": {"value": context.domain_id}},
                    {"key": "kb_id", "match": {"any": payload.kb_ids}},
                ]
            },
        }
        try:
            response = self._client.post(
                f"/collections/{collection_name}/points/query",
                headers=self._headers(),
                json=request_body,
            )
        except httpx.TimeoutException as exc:
            raise ServiceError(
                code=ErrorCode.UPSTREAM_TIMEOUT,
                message="qdrant request timed out",
                status_code=504,
                details={"service": "qdrant", "collection": collection_name},
            ) from exc
        except httpx.HTTPError as exc:
            raise ServiceError(
                code=ErrorCode.UPSTREAM_UNAVAILABLE,
                message="qdrant is unavailable",
                status_code=503,
                details={"service": "qdrant", "collection": collection_name, "error": str(exc)},
            ) from exc

        if response.status_code >= 400:
            error_code = ErrorCode.UPSTREAM_TIMEOUT if response.status_code == 408 else ErrorCode.UPSTREAM_UNAVAILABLE
            status_code = 504 if response.status_code == 408 else 503
            raise ServiceError(
                code=error_code,
                message=f"qdrant returned HTTP {response.status_code}",
                status_code=status_code,
                details={"service": "qdrant", "collection": collection_name, "status_code": response.status_code},
            )

        try:
            points = response.json().get("result", {}).get("points", [])
        except Exception as exc:
            raise ServiceError(
                code=ErrorCode.UPSTREAM_UNAVAILABLE,
                message="qdrant returned an invalid response",
                status_code=503,
                details={"service": "qdrant", "collection": collection_name, "error": str(exc)},
            ) from exc

        candidates = []
        for point in points:
            payload_data = point.get("payload", {})
            if not isinstance(payload_data, dict):
                continue
            if not _matches_filters({"metadata": payload_data.get("metadata", {})}, payload.filters):
                continue
            chunk = RetrievalChunk(
                chunk_id=str(payload_data.get("chunk_id", point.get("id"))),
                doc_id=str(payload_data.get("doc_id", "")),
                doc_name=str(payload_data.get("doc_name", "")),
                kb_id=str(payload_data.get("kb_id", "")),
                text=str(payload_data.get("text", "")),
                page_number=int(payload_data.get("page_number", 1)),
                chunk_index=int(payload_data.get("chunk_index", 0)),
                metadata=dict(payload_data.get("metadata", {})),
            )
            chunk.vector_score = round(float(point.get("score", 0.0)), 4)
            chunk.final_score = chunk.vector_score
            candidates.append(chunk)

        candidates.sort(key=lambda entry: entry.vector_score, reverse=True)
        return candidates[: payload.top_k]

    def health(self) -> str:
        try:
            response = self._client.get("/collections", headers=self._headers())
            return "ok" if response.status_code < 400 else "degraded"
        except httpx.HTTPError:
            return "unavailable"

    def _headers(self) -> dict[str, str]:
        headers = {"Content-Type": "application/json"}
        if self.api_key:
            headers["api-key"] = self.api_key
        return headers


def _vectorize(query: str, size: int = 6) -> list[float]:
    terms = _normalize_terms(query)
    if not terms:
        return [0.0] * size
    counts = Counter(" ".join(terms))
    return [round((counts.get(chr(97 + index), 0) + 1) / (len(terms) + 1), 6) for index in range(size)]


def build_vector_retriever(settings: Settings) -> VectorRetriever:
    """按 ``RETRIEVAL_VECTOR_BACKEND`` 工厂方法。"""
    if settings.RETRIEVAL_VECTOR_BACKEND == "qdrant":
        return QdrantVectorRetriever(
            base_url=settings.QDRANT_URL,
            collection_prefix=settings.QDRANT_COLLECTION_PREFIX,
            api_key=settings.QDRANT_API_KEY,
            timeout_seconds=settings.RETRIEVAL_TIMEOUT_SECONDS,
        )
    return InMemoryVectorRetriever()


def build_keyword_retriever(settings: Settings) -> KeywordRetriever:
    """按 ``RETRIEVAL_KEYWORD_BACKEND`` 工厂方法。"""
    if settings.RETRIEVAL_KEYWORD_BACKEND == "memory_bm25":
        return MemoryBm25KeywordRetriever()
    raise ValueError(f"unsupported keyword backend: {settings.RETRIEVAL_KEYWORD_BACKEND}")

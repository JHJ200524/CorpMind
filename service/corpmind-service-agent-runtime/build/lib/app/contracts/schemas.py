from datetime import datetime
from enum import StrEnum
from typing import Any

from pydantic import BaseModel, Field


class ChatRequest(BaseModel):
    query: str = Field(min_length=1, max_length=4000)
    kb_id: str | int
    conversation_id: str | None = None
    session_id: str | int | None = None
    turn_id: int | None = None
    stream: bool = True
    top_k: int = Field(default=10, ge=1, le=50)
    retrieval_threshold: float = Field(default=0.7, ge=0, le=1)
    enable_rewrite: bool = True
    enable_rerank: bool = True
    enable_agent: bool = False
    metadata: dict[str, Any] = Field(default_factory=dict)


class Citation(BaseModel):
    doc_id: str
    doc_name: str
    chunk_index: int
    text: str
    score: float
    page_number: int

    @classmethod
    def from_chunk(cls, chunk: Any) -> "Citation":
        return cls(
            doc_id=chunk.doc_id,
            doc_name=chunk.doc_name,
            chunk_index=chunk.chunk_index,
            text=chunk.text,
            score=chunk.final_score,
            page_number=chunk.page_number,
        )


class TokenUsage(BaseModel):
    input: int
    output: int


class LlmCompletion(BaseModel):
    answer: str
    provider: str | None = None
    model: str | None = None
    finish_reason: str = "stop"
    usage: TokenUsage


class ChatResponse(BaseModel):
    conversation_id: str | None = None
    session_id: int | None = None
    turn_id: int | None = None
    message_id: str
    answer: str
    citations: list[Citation]
    token_count: TokenUsage
    latency_ms: int
    model: str | None = None
    finish_reason: str | None = None
    trace_id: str | None = None


class AgentSession(BaseModel):
    session_id: str
    conversation_id: str | None = None
    kb_id: str
    user_id: str
    langgraph_state: str
    ttl_seconds: int
    created_at: datetime
    turn_id: int | None = None


class RetrievalChunk(BaseModel):
    chunk_id: str
    doc_id: str
    doc_name: str
    kb_id: str
    text: str
    page_number: int = 1
    chunk_index: int = 0
    final_score: float = 0.0


class RetrievalResponse(BaseModel):
    query: str
    rewritten_query: str | None = None
    results: list[RetrievalChunk]
    fusion_method: str
    latency_ms: int
    warnings: list[str] = Field(default_factory=list)


class SseEventType(StrEnum):
    START = "start"
    RETRIEVAL_START = "retrieval_start"
    RETRIEVAL_DONE = "retrieval_done"
    CITATION = "citation"
    TOKEN = "token"
    TOOL_CALL = "tool_call"
    TOOL_RESULT = "tool_result"
    DONE = "done"
    ERROR = "error"


class SseEnvelope(BaseModel):
    type: SseEventType
    trace_id: str
    session_id: str
    conversation_id: str | None = None
    sequence: int | None = None
    timestamp: datetime
    data: dict[str, Any] = Field(default_factory=dict)

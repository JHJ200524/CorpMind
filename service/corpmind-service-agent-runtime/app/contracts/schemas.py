"""Agent Runtime HTTP/SSE 与内部用例共用的 Pydantic 模型。

与 OpenAPI、Proto 字段对齐；校验规则在此集中定义，避免在路由层重复校验。
"""

from datetime import datetime
from enum import StrEnum
from typing import Any

from pydantic import BaseModel, Field


class ChatRequest(BaseModel):
    """一轮问答入参（由 Chat-BFF 组装）。

    字段与 OpenAPI / Proto ``ChatRequest`` 对齐；``session_id`` 与 ``conversation_id``
    至少其一由上游提供，应用层在 ``AgentRuntimeService`` 中做最终校验。
    """

    query: str = Field(min_length=1, max_length=4000)  # 用户问题正文
    kb_id: str | int  # 目标知识库标识（支持字符串或数字）
    conversation_id: str | None = None  # BFF 侧对话 ID，可与 session 复用
    session_id: str | int | None = None  # Agent 运行时会话 ID（可选）
    turn_id: int | None = None  # 单轮序号，用于 message_id 与审计
    stream: bool = True  # 是否期望流式（REST 路由按端点区分，字段保留兼容）
    top_k: int = Field(default=10, ge=1, le=50)  # 检索返回条数上限
    retrieval_threshold: float = Field(default=0.7, ge=0, le=1)  # 相似度/分数阈值
    enable_rewrite: bool = True  # 是否启用查询改写（下游 Retrieval-Svc）
    enable_rerank: bool = True  # 是否启用重排
    enable_agent: bool = False  # 是否启用 Agent 工具链（预留）
    metadata: dict[str, Any] = Field(default_factory=dict)  # 透传过滤条件等扩展


class Citation(BaseModel):
    """面向前端的引用片段（由检索块 ``RetrievalChunk`` 映射）。"""

    doc_id: str  # 文档唯一标识
    doc_name: str  # 展示用文档名
    chunk_index: int  # 块在文档内的序号
    text: str  # 引用正文片段
    score: float  # 融合/重排后的最终分数
    page_number: int  # 页码（PDF 等场景）

    @classmethod
    def from_chunk(cls, chunk: Any) -> "Citation":
        """从 ``RetrievalChunk`` 或同构对象构建引用。"""
        return cls(
            doc_id=chunk.doc_id,
            doc_name=chunk.doc_name,
            chunk_index=chunk.chunk_index,
            text=chunk.text,
            score=chunk.final_score,
            page_number=chunk.page_number,
        )


class TokenUsage(BaseModel):
    """LLM 调用消耗的 Token 计数（与 OpenAPI ``TokenUsage`` 一致）。"""

    input: int  # 提示词 / 上下文 token 数
    output: int  # 模型生成 token 数


class LlmCompletion(BaseModel):
    """LLM-Router 或 Stub 返回的单次补全结果（应用层内部 DTO）。"""

    answer: str  # 模型生成的完整答案文本
    provider: str | None = None  # 供应商标识（如 openai、ollama）
    model: str | None = None  # 实际使用的模型名
    finish_reason: str = "stop"  # 结束原因：stop、length 等
    usage: TokenUsage  # Token 用量统计


class LlmStreamChunk(BaseModel):
    """LLM-Router 返回的流式 token 片段（应用层内部 DTO）。"""

    text: str = ""
    provider: str | None = None
    model: str | None = None
    finish_reason: str | None = None
    usage: TokenUsage | None = None


class ChatResponse(BaseModel):
    """同步问答或流式 ``done`` 事件的完整结果。"""

    conversation_id: str | None = None
    session_id: int | None = None  # 数值型会话 ID（与 Proto Int64 对齐时转换）
    turn_id: int | None = None
    message_id: str  # 本轮消息唯一 ID
    answer: str  # 最终答案全文
    citations: list[Citation]  # 检索引用列表
    token_count: TokenUsage  # 对外字段名 token_count，内部来自 LlmCompletion.usage
    latency_ms: int  # 端到端耗时（毫秒）
    model: str | None = None
    finish_reason: str | None = None
    trace_id: str | None = None  # 分布式追踪 ID


class AgentSession(BaseModel):
    """可持久化的会话快照（含 LangGraph 状态 JSON 字符串）。

    由 ``SessionStore`` 按 ``domain_id`` 隔离存储；``langgraph_state`` 为序列化 JSON，
    供后续多轮或图编排恢复上下文（当前为最小字段集）。
    """

    session_id: str
    conversation_id: str | None = None
    kb_id: str
    user_id: str  # 来自 RequestContext，缺省可为 system
    langgraph_state: str  # JSON 字符串，非结构化 dict，避免存储层强绑定 schema
    ttl_seconds: int  # 建议 TTL，Redis 实现以 SETEX 为准
    created_at: datetime
    turn_id: int | None = None  # 最近一次写入的轮次


class RetrievalChunk(BaseModel):
    """检索服务返回的单个文档块（与 Retrieval-Svc 响应体同构）。"""

    chunk_id: str
    doc_id: str
    doc_name: str
    kb_id: str
    text: str
    page_number: int = 1
    chunk_index: int = 0
    final_score: float = 0.0  # 融合/重排后的分数，映射到 Citation.score


class RetrievalResponse(BaseModel):
    """检索网关 ``search`` 的聚合结果。"""

    query: str  # 原始查询
    rewritten_query: str | None = None  # 改写后的查询（未改写时为 None 或与 query 相同）
    results: list[RetrievalChunk]
    fusion_method: str  # 如 RRF、加权等
    latency_ms: int  # 检索侧耗时
    warnings: list[str] = Field(default_factory=list)  # 非致命告警（如部分 KB 跳过）


class SseEventType(StrEnum):
    """SSE 事件类型，与前端消费协议一致。"""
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
    """单条 SSE 逻辑事件（序列化前）。

    由 ``DefaultSseEventPublisher`` 编码为 ``event:`` + ``data:`` 行；
    ``sequence`` 在单次流内单调递增，便于客户端去重与排序。
    """

    type: SseEventType
    trace_id: str
    session_id: str
    conversation_id: str | None = None
    sequence: int | None = None
    timestamp: datetime
    data: dict[str, Any] = Field(default_factory=dict)  # 事件载荷，结构随 type 变化

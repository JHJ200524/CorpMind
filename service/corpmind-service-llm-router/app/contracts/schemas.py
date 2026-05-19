"""LLM-Router HTTP 请求/响应模型（OpenAI 兼容字段为主）。"""

from typing import Any, Literal
from uuid import uuid4

from pydantic import BaseModel, Field


ProviderName = Literal["ollama", "openai", "deepseek"]
ModelType = Literal["chat", "embedding", "rewrite", "rerank"]


class ChatMessage(BaseModel):
    """Chat 消息单条。"""

    role: Literal["system", "user", "assistant"]
    content: str = Field(min_length=1, description="消息正文")


class ChatChoiceMessage(BaseModel):
    """非流式 choice 中的 assistant 消息。"""

    role: Literal["assistant"] = "assistant"
    content: str = Field(description="模型输出文本")


class ChatChoice(BaseModel):
    """非流式 completion 单条 choice。"""

    index: int = Field(description="choice 序号")
    message: ChatChoiceMessage
    finish_reason: Literal["stop", "length", "content_filter"] = Field(
        default="stop",
        description="结束原因",
    )


class Usage(BaseModel):
    """Token 用量。"""

    prompt_tokens: int = Field(description="提示 token 数")
    completion_tokens: int = Field(description="生成 token 数")
    total_tokens: int = Field(description="合计 token 数")


class LLMChatRequest(BaseModel):
    """Chat Completions 入参。"""

    model: str = Field(description="模型 ID")
    messages: list[ChatMessage] = Field(min_length=1, description="对话消息列表")
    temperature: float = Field(default=0.7, ge=0, le=2, description="采样温度")
    max_tokens: int = Field(default=2048, ge=1, description="最大生成 token")
    top_p: float = Field(default=1.0, ge=0, le=1, description="nucleus 采样")
    stream: bool = Field(default=False, description="是否 SSE 流式返回")
    route_hint: ProviderName | None = Field(default=None, description="显式指定 Provider")


class LLMChatResponse(BaseModel):
    """Chat Completions 同步出参。"""

    id: str = Field(default_factory=lambda: f"chatcmpl-{uuid4()}", description="响应 ID")
    model: str
    provider: ProviderName
    choices: list[ChatChoice]
    usage: Usage


class LLMStreamChoiceDelta(BaseModel):
    """流式 delta 片段。"""

    role: Literal["assistant"] | None = None
    content: str | None = Field(default=None, description="增量文本")


class LLMStreamChoice(BaseModel):
    """流式单条 choice。"""

    index: int = 0
    delta: LLMStreamChoiceDelta
    finish_reason: Literal["stop", "length", "content_filter"] | None = None


class LLMChatStreamChunk(BaseModel):
    """流式 SSE 单帧 JSON。"""

    id: str
    object: Literal["chat.completion.chunk"] = "chat.completion.chunk"
    model: str
    provider: ProviderName
    choices: list[LLMStreamChoice]
    usage: Usage | None = Field(default=None, description="末帧可携带用量")


class EmbeddingItem(BaseModel):
    """单条 embedding 结果。"""

    index: int
    embedding: list[float]
    text: str


class LLMEmbeddingRequest(BaseModel):
    """Embeddings 入参。"""

    model: str = Field(default="bge-m3", description="embedding 模型")
    input: str | list[str] = Field(description="单条或批量文本")


class LLMEmbeddingResponse(BaseModel):
    """Embeddings 出参。"""

    model: str
    data: list[EmbeddingItem]
    usage: dict[str, int]


class LLMModel(BaseModel):
    """模型目录项。"""

    id: str
    provider: ProviderName
    type: Literal["chat", "embedding"]
    max_tokens: int
    available: bool
    description: str


class LLMModelCatalogResponse(BaseModel):
    """``GET /models`` 响应。"""

    models: list[LLMModel]


class RewriteRequest(BaseModel):
    """查询改写入参。"""

    query: str = Field(min_length=1, max_length=2000, description="原始查询")
    conversation_id: str | None = Field(default=None, description="多轮会话 ID")
    metadata: dict[str, Any] = Field(default_factory=dict, description="透传元数据")


class RewriteResponse(BaseModel):
    """查询改写出参。"""

    query: str
    rewritten_query: str
    changed: bool
    provider: ProviderName
    model: str
    metadata: dict[str, Any] = Field(default_factory=dict)


class RerankCandidate(BaseModel):
    """重排候选块。"""

    chunk_id: str
    text: str = Field(min_length=1)
    metadata: dict[str, Any] = Field(default_factory=dict)


class RerankRequest(BaseModel):
    """重排入参。"""

    query: str = Field(min_length=1, description="查询文本")
    candidates: list[RerankCandidate] = Field(min_length=1, description="待打分候选")


class RerankResult(BaseModel):
    """单块重排分。"""

    chunk_id: str
    score: float


class RerankResponse(BaseModel):
    """重排出参。"""

    provider: ProviderName
    model: str
    results: list[RerankResult]

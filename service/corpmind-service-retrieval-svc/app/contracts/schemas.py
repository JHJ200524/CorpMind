"""Retrieval-Svc HTTP 请求/响应 Pydantic 模型。"""

from typing import Any, Literal

from pydantic import BaseModel, Field


class RetrievalRequest(BaseModel):
    """检索入参（Agent-Runtime / 内网直连）。"""

    query: str = Field(min_length=1, max_length=2000, description="用户查询文本")
    kb_ids: list[str] = Field(min_length=1, description="目标知识库 ID 列表")
    top_k: int = Field(default=10, ge=1, le=100, description="最终返回条数上限")
    retrieval_type: Literal["hybrid", "vector_only", "keyword_only"] = Field(
        default="hybrid",
        description="检索模式；路由层可覆盖为 vector_only / keyword_only",
    )
    filters: dict[str, Any] = Field(default_factory=dict, description="元数据过滤条件")
    enable_rewrite: bool = Field(default=True, description="是否调用查询改写")
    enable_rerank: bool = Field(default=True, description="是否调用重排")
    score_threshold: float = Field(default=0.0, ge=0, le=1, description="最终分数下限")
    conversation_id: str | None = Field(default=None, description="多轮上下文 ID，供改写使用")


class BoundingBox(BaseModel):
    """版面坐标框（PDF 等场景，可选）。"""

    x1: float = Field(default=0.0, description="左上角 x")
    y1: float = Field(default=0.0, description="左上角 y")
    x2: float = Field(default=0.0, description="右下角 x")
    y2: float = Field(default=0.0, description="右下角 y")


class RetrievalChunk(BaseModel):
    """单条检索命中文档块。"""

    chunk_id: str = Field(description="块唯一 ID")
    doc_id: str = Field(description="所属文档 ID")
    doc_name: str = Field(description="文档展示名")
    kb_id: str = Field(description="知识库 ID")
    text: str = Field(description="块正文")
    page_number: int = Field(default=1, description="页码")
    chunk_index: int = Field(default=0, description="块在文档内序号")
    vector_score: float = Field(default=0.0, description="向量相似度分")
    bm25_score: float = Field(default=0.0, description="BM25 分")
    fusion_score: float = Field(default=0.0, description="RRF 融合分")
    rerank_score: float = Field(default=0.0, description="重排模型分")
    final_score: float = Field(default=0.0, description="对外排序用最终分")
    bbox: BoundingBox = Field(default_factory=BoundingBox, description="版面框")
    metadata: dict[str, Any] = Field(default_factory=dict, description="扩展元数据")


class RetrievalResponse(BaseModel):
    """检索出参。"""

    query: str = Field(description="原始查询")
    rewritten_query: str | None = Field(default=None, description="改写后查询；未改写时为 None")
    results: list[RetrievalChunk] = Field(description="命中块列表")
    fusion_method: str = Field(description="融合方式：RRF / NONE 等")
    latency_ms: int = Field(description="检索耗时毫秒")
    warnings: list[str] = Field(default_factory=list, description="非致命告警")


class RewriteResponse(BaseModel):
    """查询改写结果（与 LLM-Router 同构）。"""

    query: str
    rewritten_query: str
    changed: bool
    provider: str
    model: str
    metadata: dict[str, Any] = Field(default_factory=dict)


class RerankResult(BaseModel):
    """单块重排分数。"""

    chunk_id: str
    score: float


class RerankResponse(BaseModel):
    """重排批量结果。"""

    provider: str
    model: str
    results: list[RerankResult]

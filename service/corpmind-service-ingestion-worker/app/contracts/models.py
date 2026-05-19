"""入库领域实体与处理结果模型。"""

from enum import StrEnum

from pydantic import BaseModel, Field


class TaskStatus(StrEnum):
    """``ingestion_tasks`` 任务状态（与编排侧约定）。"""

    PENDING = "PENDING"
    RUNNING = "RUNNING"
    SUCCEEDED = "SUCCEEDED"
    FAILED = "FAILED"
    RETRYING = "RETRYING"
    CANCELLED = "CANCELLED"


class FailureCategory(StrEnum):
    """失败阶段分类，便于重试与告警。"""

    PARSER_FAILURE = "PARSER_FAILURE"
    CHUNKING_FAILURE = "CHUNKING_FAILURE"
    EMBEDDING_FAILURE = "EMBEDDING_FAILURE"
    VECTOR_STORE_FAILURE = "VECTOR_STORE_FAILURE"
    PROJECTION_UPDATE_FAILURE = "PROJECTION_UPDATE_FAILURE"


class ChunkRecord(BaseModel):
    """分块后的可索引记录。"""

    chunk_id: str = Field(description="块 ID")
    domain_id: str = Field(description="租户域 ID")
    kb_id: str = Field(description="知识库 ID")
    doc_id: str = Field(description="文档 ID")
    doc_name: str = Field(description="文档名")
    chunk_index: int = Field(description="块序号")
    page_number: int = Field(description="页码")
    content_text: str = Field(description="块正文")
    metadata_json: dict[str, object] = Field(default_factory=dict, description="扩展元数据")


class ProcessingResult(BaseModel):
    """单次 ``process`` 执行结果（日志/指标用）。"""

    task_id: int = Field(description="任务 ID")
    status: TaskStatus = Field(description="终态")
    chunks_written: int = Field(description="写入块数")
    vectors_written: int = Field(description="写入向量数")
    failure_category: FailureCategory | None = Field(default=None, description="失败分类")
    idempotent_replay: bool = Field(default=False, description="是否为幂等重复消费跳过")

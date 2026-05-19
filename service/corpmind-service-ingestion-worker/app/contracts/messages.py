"""Redis Stream / MQ 投递的入库任务消息体。"""

from datetime import datetime

from pydantic import AliasChoices, BaseModel, ConfigDict, Field


class IngestionTaskMessage(BaseModel):
    """由 Ingestion-Orch 投递的单文档入库任务。

    支持 camelCase 与 snake_case 别名，便于与 Java 侧 JSON 互操作。
    """

    model_config = ConfigDict(populate_by_name=True)

    task_id: int = Field(validation_alias=AliasChoices("taskId", "task_id"), serialization_alias="taskId", description="任务主键")
    kb_id: int | str = Field(validation_alias=AliasChoices("kbId", "kb_id"), serialization_alias="kbId", description="知识库 ID")
    document_id: int | str = Field(
        validation_alias=AliasChoices("documentId", "document_id"),
        serialization_alias="documentId",
        description="文档 ID",
    )
    object_key: str = Field(
        validation_alias=AliasChoices("objectKey", "object_key"),
        serialization_alias="objectKey",
        description="MinIO 对象键",
    )
    source_name: str = Field(
        validation_alias=AliasChoices("sourceName", "source_name"),
        serialization_alias="sourceName",
        description="原始文件名",
    )
    document_type: str = Field(
        validation_alias=AliasChoices("documentType", "document_type"),
        serialization_alias="documentType",
        description="文档类型/MIME 类别",
    )
    domain_id: str | int = Field(
        validation_alias=AliasChoices("domainId", "domain_id"),
        serialization_alias="domainId",
        description="租户域 ID",
    )
    trace_id: str = Field(
        default="",
        validation_alias=AliasChoices("traceId", "trace_id"),
        serialization_alias="traceId",
        description="链路追踪 ID",
    )
    chunk_strategy: str = Field(
        default="fixed",
        validation_alias=AliasChoices("chunkStrategy", "chunk_strategy"),
        serialization_alias="chunkStrategy",
        description="分块策略名",
    )
    chunk_size: int = Field(
        default=512,
        validation_alias=AliasChoices("chunkSize", "chunk_size"),
        serialization_alias="chunkSize",
        description="块最大字符/ token 规模",
    )
    chunk_overlap: int = Field(
        default=64,
        validation_alias=AliasChoices("chunkOverlap", "chunk_overlap"),
        serialization_alias="chunkOverlap",
        description="相邻块重叠长度",
    )
    tags: list[str] = Field(default_factory=list, description="标签")
    uploaded_by: str = Field(
        default="system",
        validation_alias=AliasChoices("uploadedBy", "uploaded_by"),
        serialization_alias="uploadedBy",
        description="上传用户",
    )
    version: int = Field(default=1, description="文档版本，参与幂等键")
    created_at: datetime | None = Field(
        default=None,
        validation_alias=AliasChoices("createdAt", "created_at"),
        serialization_alias="createdAt",
        description="任务创建时间",
    )

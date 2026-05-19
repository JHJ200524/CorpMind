"""Ingestion-Worker 各处理阶段端口。"""

from abc import ABC, abstractmethod

from app.contracts.messages import IngestionTaskMessage
from app.contracts.models import ChunkRecord, FailureCategory, TaskStatus


class TaskMessageConsumer(ABC):
    """任务消息消费者（如 Redis Stream）。"""

    @abstractmethod
    def consume(self) -> IngestionTaskMessage | None:
        """拉取下一条消息；无消息时返回 None。"""
        raise NotImplementedError

    @abstractmethod
    def ack(self, message: IngestionTaskMessage) -> None:
        """确认消息已处理。"""
        raise NotImplementedError


class Parser(ABC):
    """文档解析：对象存储 → 纯文本。"""

    @abstractmethod
    def parse(self, message: IngestionTaskMessage) -> str:
        """返回文档全文或抽取文本。"""
        raise NotImplementedError


class Chunker(ABC):
    """文本分块。"""

    @abstractmethod
    def chunk(self, text: str, message: IngestionTaskMessage) -> list[ChunkRecord]:
        """按策略将文本切分为块记录列表。"""
        raise NotImplementedError


class EmbeddingProvider(ABC):
    """块向量化。"""

    @abstractmethod
    def embed(self, chunks: list[ChunkRecord], message: IngestionTaskMessage) -> list[list[float]]:
        """与 chunks 等长的向量列表。"""
        raise NotImplementedError


class VectorStore(ABC):
    """向量索引写入（如 Qdrant）。"""

    @abstractmethod
    def upsert(
        self,
        message: IngestionTaskMessage,
        chunks: list[ChunkRecord],
        embeddings: list[list[float]],
    ) -> None:
        """写入或更新向量点。"""
        raise NotImplementedError


class ProjectionStore(ABC):
    """检索侧投影/元数据表（可选）。"""

    @abstractmethod
    def upsert(self, message: IngestionTaskMessage, chunks: list[ChunkRecord]) -> None:
        """同步块元数据到搜索投影。"""
        raise NotImplementedError


class TaskStateUpdater(ABC):
    """``ingestion_tasks`` 状态与进度回写。"""

    @abstractmethod
    def update(
        self,
        message: IngestionTaskMessage,
        status: TaskStatus,
        failure_category: FailureCategory | None,
        *,
        progress: int | None = None,
        error_message: str | None = None,
        chunks_written: int = 0,
        vectors_written: int = 0,
    ) -> None:
        """更新任务行状态与统计字段。"""
        raise NotImplementedError

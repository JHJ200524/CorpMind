"""入库流水线用例：解析 → 分块 → 向量化 → 写向量库 → 投影 → 状态回写。"""

from app.contracts.messages import IngestionTaskMessage
from app.contracts.models import FailureCategory, ProcessingResult, TaskStatus
from app.domain.ports import Chunker, EmbeddingProvider, Parser, ProjectionStore, TaskStateUpdater, VectorStore


class IngestionWorkerService:
    """单任务处理编排；进程内幂等集避免重复消费。"""

    def __init__(
        self,
        *,
        parser: Parser,
        chunker: Chunker,
        embedding_provider: EmbeddingProvider,
        vector_store: VectorStore,
        projection_store: ProjectionStore,
        task_state_updater: TaskStateUpdater,
    ) -> None:
        """注入各阶段端口实现。"""
        self.parser = parser
        self.chunker = chunker
        self.embedding_provider = embedding_provider
        self.vector_store = vector_store
        self.projection_store = projection_store
        self.task_state_updater = task_state_updater
        self._processed_keys: set[str] = set()

    @staticmethod
    def _idempotency_key(message: IngestionTaskMessage) -> str:
        """幂等指纹：task + document + version。"""
        return f"{message.task_id}:{message.document_id}:{message.version}"

    def process(self, message: IngestionTaskMessage) -> ProcessingResult:
        """处理一条入库消息；异常时分类并回写 FAILED。

        Args:
            message: Stream 反序列化后的任务消息。

        Returns:
            处理结果摘要（含是否幂等跳过）。
        """
        fingerprint = self._idempotency_key(message)
        if fingerprint in self._processed_keys:
            return ProcessingResult(
                task_id=message.task_id,
                status=TaskStatus.SUCCEEDED,
                chunks_written=0,
                vectors_written=0,
                idempotent_replay=True,
            )

        self.task_state_updater.update(message, TaskStatus.RUNNING, None, progress=10)
        try:
            parsed = self.parser.parse(message)
            chunks = self.chunker.chunk(parsed, message)
            embeddings = self.embedding_provider.embed(chunks, message)
            self.vector_store.upsert(message, chunks, embeddings)
            self.projection_store.upsert(message, chunks)
            self.task_state_updater.update(
                message,
                TaskStatus.SUCCEEDED,
                None,
                progress=100,
                chunks_written=len(chunks),
                vectors_written=len(embeddings),
            )
            self._processed_keys.add(fingerprint)
            return ProcessingResult(
                task_id=message.task_id,
                status=TaskStatus.SUCCEEDED,
                chunks_written=len(chunks),
                vectors_written=len(embeddings),
                idempotent_replay=False,
            )
        except Exception as exc:  # pragma: no cover - classification logic tested below.
            category = self._classify_failure(exc)
            self.task_state_updater.update(
                message,
                TaskStatus.FAILED,
                category,
                progress=100,
                error_message=str(exc)[:1000],
            )
            return ProcessingResult(
                task_id=message.task_id,
                status=TaskStatus.FAILED,
                chunks_written=0,
                vectors_written=0,
                failure_category=category,
                idempotent_replay=False,
            )

    @staticmethod
    def _classify_failure(exc: Exception) -> FailureCategory:
        """按异常类型名映射失败阶段。"""
        name = exc.__class__.__name__
        if name == "UnsupportedDocumentError":
            return FailureCategory.PARSER_FAILURE
        if name == "ChunkingError":
            return FailureCategory.CHUNKING_FAILURE
        if name == "EmbeddingError":
            return FailureCategory.EMBEDDING_FAILURE
        if name == "VectorStoreError":
            return FailureCategory.VECTOR_STORE_FAILURE
        if name == "ProjectionStoreError":
            return FailureCategory.PROJECTION_UPDATE_FAILURE
        return FailureCategory.PARSER_FAILURE

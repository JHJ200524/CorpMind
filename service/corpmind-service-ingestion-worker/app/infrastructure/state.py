"""任务状态回写：内存与 PostgreSQL。"""

from __future__ import annotations

import json

from app.contracts.messages import IngestionTaskMessage
from app.contracts.models import FailureCategory, TaskStatus
from app.domain.ports import TaskStateUpdater


class PostgresTaskStateUpdater(TaskStateUpdater):
    def __init__(self, *, dsn: str) -> None:
        try:
            import psycopg
        except ImportError as exc:  # pragma: no cover - depends on runtime extras.
            raise RuntimeError("psycopg package is required for INGESTION_STATE_BACKEND=postgres") from exc
        self._psycopg = psycopg
        self._dsn = dsn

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
        payload = {
            "failure_category": failure_category,
            "chunks_written": chunks_written,
            "vectors_written": vectors_written,
            "trace_id": message.trace_id,
            "version": message.version,
        }
        with self._psycopg.connect(self._dsn) as conn:
            with conn.cursor() as cur:
                cur.execute("SELECT set_config('app.domain_id', %s, true)", (str(message.domain_id),))
                if status == TaskStatus.RUNNING:
                    self._mark_running(cur, message, progress)
                elif status == TaskStatus.SUCCEEDED:
                    self._mark_succeeded(cur, message, progress, payload)
                elif status == TaskStatus.FAILED:
                    self._mark_failed(cur, message, progress, error_message, payload, failure_category)

    def _mark_running(self, cur, message: IngestionTaskMessage, progress: int | None) -> None:
        cur.execute(
            """
            UPDATE ingestion_tasks
               SET status = 'RUNNING',
                   progress = COALESCE(%s, progress),
                   error_message = NULL,
                   started_at = COALESCE(started_at, NOW()),
                   updated_at = NOW()
             WHERE id = %s AND domain_id = %s AND status <> 'CANCELLED'
            """,
            (progress, message.task_id, int(message.domain_id)),
        )
        cur.execute(
            """
            UPDATE documents_meta
               SET parse_status = 'RUNNING',
                   index_status = 'PENDING',
                   updated_at = NOW()
             WHERE id = %s AND domain_id = %s
            """,
            (int(message.document_id), int(message.domain_id)),
        )

    def _mark_succeeded(
        self,
        cur,
        message: IngestionTaskMessage,
        progress: int | None,
        payload: dict[str, object],
    ) -> None:
        cur.execute(
            """
            UPDATE ingestion_tasks
               SET status = 'SUCCEEDED',
                   progress = COALESCE(%s, 100),
                   error_message = NULL,
                   payload = %s::jsonb,
                   finished_at = NOW(),
                   updated_at = NOW()
             WHERE id = %s AND domain_id = %s AND status <> 'CANCELLED'
            """,
            (progress, json.dumps(payload), message.task_id, int(message.domain_id)),
        )
        cur.execute(
            """
            UPDATE documents_meta
               SET parse_status = 'SUCCEEDED',
                   index_status = 'SUCCEEDED',
                   preview_summary = COALESCE(preview_summary, ''),
                   updated_at = NOW()
             WHERE id = %s AND domain_id = %s
            """,
            (int(message.document_id), int(message.domain_id)),
        )

    def _mark_failed(
        self,
        cur,
        message: IngestionTaskMessage,
        progress: int | None,
        error_message: str | None,
        payload: dict[str, object],
        failure_category: FailureCategory | None,
    ) -> None:
        parse_status = "FAILED" if failure_category in {FailureCategory.PARSER_FAILURE, FailureCategory.CHUNKING_FAILURE} else "SUCCEEDED"
        index_status = "FAILED"
        cur.execute(
            """
            UPDATE ingestion_tasks
               SET status = 'FAILED',
                   progress = COALESCE(%s, progress),
                   error_message = %s,
                   payload = %s::jsonb,
                   finished_at = NOW(),
                   updated_at = NOW()
             WHERE id = %s AND domain_id = %s AND status <> 'CANCELLED'
            """,
            (progress, error_message, json.dumps(payload), message.task_id, int(message.domain_id)),
        )
        cur.execute(
            """
            UPDATE documents_meta
               SET parse_status = %s,
                   index_status = %s,
                   updated_at = NOW()
             WHERE id = %s AND domain_id = %s
            """,
            (parse_status, index_status, int(message.document_id), int(message.domain_id)),
        )

"""Redis Stream 消费与 ACK。"""

from __future__ import annotations

from dataclasses import dataclass
from typing import Any

from app.contracts.messages import IngestionTaskMessage
from app.domain.ports import TaskMessageConsumer


@dataclass(frozen=True)
class RedisStreamSettings:
    redis_url: str
    stream_key: str
    group: str
    consumer: str
    block_ms: int
    count: int


class RedisStreamTaskConsumer(TaskMessageConsumer):
    def __init__(self, settings: RedisStreamSettings) -> None:
        try:
            import redis
        except ImportError as exc:  # pragma: no cover - depends on runtime extras.
            raise RuntimeError("redis package is required to consume ingestion tasks") from exc

        self.settings = settings
        self._client = redis.Redis.from_url(settings.redis_url, decode_responses=True)
        self._message_ids: dict[str, str] = {}
        self._ensure_group()

    def consume(self) -> IngestionTaskMessage | None:
        records = self._client.xreadgroup(
            self.settings.group,
            self.settings.consumer,
            streams={self.settings.stream_key: ">"},
            count=self.settings.count,
            block=self.settings.block_ms,
        )
        if not records:
            return None
        _stream_name, messages = records[0]
        if not messages:
            return None
        message_id, body = messages[0]
        message = IngestionTaskMessage.model_validate(_normalize_body(body))
        self._message_ids[self._key(message)] = message_id
        return message

    def ack(self, message: IngestionTaskMessage) -> None:
        message_id = self._message_ids.pop(self._key(message), None)
        if message_id is not None:
            self._client.xack(self.settings.stream_key, self.settings.group, message_id)

    def _ensure_group(self) -> None:
        try:
            self._client.xgroup_create(self.settings.stream_key, self.settings.group, id="0", mkstream=True)
        except Exception as exc:
            if "BUSYGROUP" not in str(exc):
                raise

    @staticmethod
    def _key(message: IngestionTaskMessage) -> str:
        return f"{message.task_id}:{message.document_id}:{message.version}"


def _normalize_body(body: dict[Any, Any]) -> dict[str, Any]:
    normalized: dict[str, Any] = {}
    for key, value in body.items():
        normalized[str(key)] = value.decode("utf-8") if isinstance(value, bytes) else value
    return normalized

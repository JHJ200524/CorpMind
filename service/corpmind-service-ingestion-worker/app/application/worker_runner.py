"""Redis Stream 消费主循环（独立进程入口）。"""

import logging
import time

from app.core.config import get_settings
from app.core.dependencies import get_configured_worker_service
from app.infrastructure.stream import RedisStreamSettings, RedisStreamTaskConsumer

logger = logging.getLogger(__name__)


def main() -> None:
    """阻塞消费 ``INGESTION_STREAM_KEY``，处理成功后 XACK。"""
    settings = get_settings()
    logging.basicConfig(level=settings.LOG_LEVEL.upper(), format="%(asctime)s %(levelname)s %(name)s %(message)s")
    service = get_configured_worker_service()
    consumer = RedisStreamTaskConsumer(
        RedisStreamSettings(
            redis_url=settings.REDIS_URL,
            stream_key=settings.INGESTION_STREAM_KEY,
            group=settings.INGESTION_STREAM_GROUP,
            consumer=settings.INGESTION_STREAM_CONSUMER,
            block_ms=settings.INGESTION_STREAM_BLOCK_MS,
            count=settings.INGESTION_STREAM_COUNT,
        )
    )
    logger.info("ingestion worker started stream=%s group=%s", settings.INGESTION_STREAM_KEY, settings.INGESTION_STREAM_GROUP)
    while True:
        message = consumer.consume()
        if message is None:
            time.sleep(settings.INGESTION_EMPTY_POLL_SLEEP_SECONDS)
            continue
        result = service.process(message)
        consumer.ack(message)
        logger.info(
            "ingestion task processed task_id=%s status=%s chunks=%s vectors=%s replay=%s",
            result.task_id,
            result.status,
            result.chunks_written,
            result.vectors_written,
            result.idempotent_replay,
        )


if __name__ == "__main__":
    main()

import json

from app.contracts.schemas import SseEnvelope
from app.domain.ports import SseEventPublisher


class DefaultSseEventPublisher(SseEventPublisher):
    def publish(self, envelope: SseEnvelope) -> bytes:
        data = envelope.model_dump_json()
        return f"event: {envelope.type}\ndata: {data}\n\n".encode("utf-8")

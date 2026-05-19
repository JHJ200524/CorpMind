from typing import Protocol


class RagGrpcAdapter(Protocol):
    def bind(self) -> None:
        """Future gRPC adapter placeholder backed by docs/proto/rag.proto."""

from typing import Protocol


class RagGrpcAdapter(Protocol):
    """Future adapter contract for generated rag.proto clients/servers."""

    def bind(self) -> None:
        """Attach generated gRPC handlers when runtime transport switches from HTTP."""

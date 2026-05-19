from abc import ABC, abstractmethod

from app.contracts.schemas import AgentSession, ChatRequest, Citation, LlmCompletion, RetrievalResponse, SseEnvelope
from app.core.trace import RequestContext


class RetrievalGateway(ABC):
    @abstractmethod
    def search(self, payload: ChatRequest, context: RequestContext) -> RetrievalResponse:
        raise NotImplementedError


class LlmRouterGateway(ABC):
    @abstractmethod
    def complete(
        self,
        payload: ChatRequest,
        citations: list[Citation],
        context: RequestContext,
    ) -> LlmCompletion:
        raise NotImplementedError


class SessionStore(ABC):
    @abstractmethod
    def put(self, session: AgentSession, context: RequestContext) -> None:
        raise NotImplementedError

    @abstractmethod
    def get(self, session_id: str, context: RequestContext) -> AgentSession:
        raise NotImplementedError

    @abstractmethod
    def delete(self, session_id: str, context: RequestContext) -> None:
        raise NotImplementedError


class SseEventPublisher(ABC):
    @abstractmethod
    def publish(self, envelope: SseEnvelope) -> bytes:
        raise NotImplementedError

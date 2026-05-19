from __future__ import annotations

from typing import Protocol

from app.contracts.schemas import AgentSession
from app.core.errors import ErrorCode, ServiceError
from app.core.trace import RequestContext
from app.domain.ports import SessionStore

try:
    from redis import Redis
except ImportError:  # pragma: no cover - dependency availability is environment-specific
    Redis = None  # type: ignore[assignment]


class InMemorySessionStore(SessionStore):
    def __init__(self) -> None:
        self._store: dict[str, AgentSession] = {}

    @staticmethod
    def _key(session_id: str, context: RequestContext) -> str:
        return f"{context.domain_id}:{session_id}"

    def put(self, session: AgentSession, context: RequestContext) -> None:
        self._store[self._key(session.session_id, context)] = session

    def get(self, session_id: str, context: RequestContext) -> AgentSession:
        session = self._store.get(self._key(session_id, context))
        if session is None:
            raise _session_not_found(session_id)
        return session

    def delete(self, session_id: str, context: RequestContext) -> None:
        self._store.pop(self._key(session_id, context), None)


class RedisLike(Protocol):
    def setex(self, name: str, time: int, value: str) -> object:
        ...

    def get(self, name: str) -> str | bytes | None:
        ...

    def delete(self, name: str) -> int:
        ...


class RedisSessionStore(SessionStore):
    def __init__(self, *, redis_client: RedisLike, ttl_seconds: int) -> None:
        self.redis_client = redis_client
        self.ttl_seconds = ttl_seconds

    @staticmethod
    def _key(session_id: str, context: RequestContext) -> str:
        return f"agent-runtime:{context.domain_id}:{session_id}"

    def put(self, session: AgentSession, context: RequestContext) -> None:
        self.redis_client.setex(self._key(session.session_id, context), self.ttl_seconds, session.model_dump_json())

    def get(self, session_id: str, context: RequestContext) -> AgentSession:
        payload = self.redis_client.get(self._key(session_id, context))
        if payload is None:
            raise _session_not_found(session_id)
        if isinstance(payload, bytes):
            payload = payload.decode("utf-8")
        return AgentSession.model_validate_json(payload)

    def delete(self, session_id: str, context: RequestContext) -> None:
        self.redis_client.delete(self._key(session_id, context))

    @classmethod
    def from_url(cls, *, redis_url: str, ttl_seconds: int) -> "RedisSessionStore":
        if Redis is None:
            raise ServiceError(
                code=ErrorCode.UPSTREAM_UNAVAILABLE,
                message="redis dependency is not installed",
                status_code=503,
                details={"dependency": "redis"},
            )
        return cls(redis_client=Redis.from_url(redis_url, decode_responses=True), ttl_seconds=ttl_seconds)


def _session_not_found(session_id: str) -> ServiceError:
    return ServiceError(
        code=ErrorCode.NOT_FOUND,
        message="session not found",
        status_code=404,
        details={"session_id": session_id},
    )

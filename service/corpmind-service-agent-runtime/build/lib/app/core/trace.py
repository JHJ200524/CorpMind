from dataclasses import dataclass, field


@dataclass(slots=True)
class RequestContext:
    domain_id: str
    user_id: str | None
    trace_id: str
    request_id: str
    headers: dict[str, str] = field(default_factory=dict)

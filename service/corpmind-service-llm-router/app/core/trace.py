"""单次请求的链路上下文。"""

from dataclasses import dataclass, field


@dataclass(slots=True)
class RequestContext:
    """不可变请求上下文。

    Attributes:
        domain_id: 租户/域 ID。
        user_id: 用户 ID，可选。
        trace_id: 追踪 ID。
        request_id: 请求 ID。
        headers: 透传头子集。
    """

    domain_id: str
    user_id: str | None
    trace_id: str
    request_id: str
    headers: dict[str, str] = field(default_factory=dict)

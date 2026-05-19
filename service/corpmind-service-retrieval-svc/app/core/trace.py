"""单次请求的链路上下文。"""

from dataclasses import dataclass, field


@dataclass(slots=True)
class RequestContext:
    """不可变请求上下文（值对象）。

    Attributes:
        domain_id: 租户/域标识，强约束。
        user_id: 用户 ID，可为空。
        trace_id: 分布式追踪 ID。
        request_id: 单次 HTTP 请求 ID。
        headers: 向下游透传的头子集。
    """

    domain_id: str
    user_id: str | None
    trace_id: str
    request_id: str
    headers: dict[str, str] = field(default_factory=dict)

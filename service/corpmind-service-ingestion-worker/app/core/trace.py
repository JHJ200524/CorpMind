"""出站调用链路上下文（Worker 消费场景）。"""

from dataclasses import dataclass, field


@dataclass(slots=True)
class TraceContext:
    """任务处理时的追踪上下文。

    Attributes:
        domain_id: 租户域 ID。
        trace_id: 追踪 ID。
        request_id: 可选请求 ID。
        headers: 透传头。
    """

    domain_id: str
    trace_id: str
    request_id: str | None = None
    headers: dict[str, str] = field(default_factory=dict)

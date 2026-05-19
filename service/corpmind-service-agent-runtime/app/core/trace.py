"""单次请求的链路上下文（租户、用户、Trace）。

由 Gateway/Chat-BFF 注入的可信头解析而来，贯穿检索、LLM 与日志关联。
"""

from dataclasses import dataclass, field


@dataclass(slots=True)
class RequestContext:
    """不可变请求上下文（值对象）。

    Attributes:
        domain_id: 租户/域标识，强约束字段。
        user_id: 用户标识，可为空（系统任务场景）。
        trace_id: 分布式追踪 ID。
        request_id: 单次 HTTP 请求 ID。
        headers: 需要向下游透传的头子集。
    """

    domain_id: str
    user_id: str | None
    trace_id: str
    request_id: str
    headers: dict[str, str] = field(default_factory=dict)

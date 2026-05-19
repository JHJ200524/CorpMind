"""出站调用 LLM-Router 时的追踪头构造。"""

from uuid import uuid4

from app.core.config import Settings


def build_trace_headers(settings: Settings, domain_id: str, trace_id: str | None = None) -> dict[str, str]:
    """生成 ``X-Domain-Id`` / ``X-Trace-Id`` 等最小透传头。"""
    return {
        settings.HEADER_DOMAIN_ID: domain_id,
        settings.HEADER_TRACE_ID: trace_id or str(uuid4()),
    }

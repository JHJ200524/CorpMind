"""健康检查响应构造。"""

from datetime import UTC, datetime


def health_payload(service: str, checks: dict[str, str] | None = None) -> dict[str, object]:
    """生成 ``/health`` 与 ``/ready`` 共用的 JSON 结构。"""
    return {
        "status": "ok",
        "service": service,
        "timestamp": datetime.now(UTC).isoformat(),
        "checks": checks or {},
    }

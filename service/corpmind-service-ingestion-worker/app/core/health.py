"""健康检查响应构造。"""

from datetime import UTC, datetime


def health_payload(service: str, checks: dict[str, str] | None = None) -> dict[str, object]:
    """生成 ``/health`` / ``/ready`` JSON。"""
    return {
        "status": "ok",
        "service": service,
        "timestamp": datetime.now(UTC).isoformat(),
        "checks": checks or {},
    }

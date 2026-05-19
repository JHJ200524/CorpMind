"""Kubernetes 风格健康检查响应构造。"""

from datetime import UTC, datetime


def health_payload(service: str, checks: dict[str, str] | None = None) -> dict[str, object]:
    """生成 ``/health`` 与 ``/ready`` 共用的 JSON 结构。

    Args:
        service: 服务名（通常为 ``APP_NAME``）。
        checks: 可选子检查项，如 ``grpc``、``agent_runtime``。
    """
    return {
        "status": "ok",
        "service": service,
        "timestamp": datetime.now(UTC).isoformat(),
        "checks": checks or {},
    }

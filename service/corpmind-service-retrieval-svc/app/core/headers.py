"""内网鉴权与请求上下文构建。"""

from uuid import uuid4

from fastapi import Request

from app.core.config import Settings
from app.core.errors import ErrorCode, ServiceError
from app.core.trace import RequestContext


def verify_internal_token(request: Request, settings: Settings) -> None:
    """校验 ``Authorization: Bearer`` 与 ``INTERNAL_API_TOKEN``。

    Raises:
        ServiceError: Token 不匹配时 401。
    """
    expected = settings.INTERNAL_API_TOKEN.strip()
    provided = request.headers.get("Authorization", "").removeprefix("Bearer ").strip()

    if expected and provided != expected:
        raise ServiceError(
            code=ErrorCode.UNAUTHORIZED,
            message="invalid internal api token",
            details={},
            status_code=401,
        )


def build_request_context(request: Request, settings: Settings) -> RequestContext:
    """从 HTTP 头组装 ``RequestContext``；缺失 ``X-Domain-Id`` 时拒绝。

    Raises:
        ServiceError: 缺少域 ID 时 400。
    """
    domain_id = request.headers.get(settings.HEADER_DOMAIN_ID, "").strip()
    if not domain_id:
        raise ServiceError(
            code=ErrorCode.VALIDATION_ERROR,
            message="missing required header X-Domain-Id",
            details={"header": settings.HEADER_DOMAIN_ID},
            status_code=400,
        )

    trace_id = request.headers.get(settings.HEADER_TRACE_ID, "").strip() or str(uuid4())
    request_id = request.headers.get(settings.HEADER_REQUEST_ID, "").strip() or str(uuid4())
    user_id = request.headers.get(settings.HEADER_USER_ID, "").strip() or None

    return RequestContext(
        domain_id=domain_id,
        user_id=user_id,
        trace_id=trace_id,
        request_id=request_id,
        headers={
            settings.HEADER_DOMAIN_ID: domain_id,
            settings.HEADER_TRACE_ID: trace_id,
            settings.HEADER_REQUEST_ID: request_id,
        },
    )

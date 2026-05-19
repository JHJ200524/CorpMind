from uuid import uuid4

from fastapi import Request

from app.core.config import Settings
from app.core.errors import ErrorCode, ServiceError
from app.core.trace import RequestContext


def verify_internal_token(request: Request, settings: Settings) -> None:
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

"""内网 HTTP 鉴权与请求上下文构建。

Agent Runtime 面向服务间调用：校验 ``INTERNAL_API_TOKEN``，并要求 ``X-Domain-Id``。
终端用户 JWT 在 Gateway 已校验，本服务信任 BFF 透传头（仍防伪造需配合网络策略）。
"""

from uuid import uuid4

from fastapi import Request

from app.core.config import Settings
from app.core.errors import ErrorCode, ServiceError
from app.core.trace import RequestContext


def verify_internal_token(request: Request, settings: Settings) -> None:
    """校验 ``Authorization: Bearer`` 与配置的 ``INTERNAL_API_TOKEN``。

    Raises:
        ServiceError: Token 不匹配时 ``UNAUTHORIZED``（401）。
    """
    expected = settings.INTERNAL_API_TOKEN.strip()
    # 仅校验 Bearer 令牌体，不要求 scheme 大小写变体以外的格式
    provided = request.headers.get("Authorization", "").removeprefix("Bearer ").strip()

    # expected 为空时不强制鉴权（仅 dev 场景；生产必须配置非空 Token）
    if expected and provided != expected:
        raise ServiceError(
            code=ErrorCode.UNAUTHORIZED,
            message="invalid internal api token",
            details={},
            status_code=401,
        )


def build_request_context(request: Request, settings: Settings) -> RequestContext:
    """从 HTTP 头组装 ``RequestContext``；缺失域 ID 时拒绝请求。

    Raises:
        ServiceError: 缺少 ``X-Domain-Id`` 时 ``VALIDATION_ERROR``（400）。
    """
    domain_id = request.headers.get(settings.HEADER_DOMAIN_ID, "").strip()
    if not domain_id:
        raise ServiceError(
            code=ErrorCode.VALIDATION_ERROR,
            message="missing required header X-Domain-Id",
            details={"header": settings.HEADER_DOMAIN_ID},
            status_code=400,
        )

    # 缺失 Trace/Request ID 时本地生成，保证日志与下游可关联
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

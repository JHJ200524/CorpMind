"""统一业务错误码与 FastAPI 异常映射。

对外 JSON 形态与 Java ``convention`` 模块语义对齐：``code``、``message``、``trace_id``、
``retryable``、``details``。流式场景下部分错误改由 SSE ``error`` 事件承载。
"""

from enum import StrEnum
from typing import Any

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from pydantic import BaseModel, Field


class ErrorCode(StrEnum):
    """平台级错误码枚举（与网关/BFF 约定保持一致）。"""

    VALIDATION_ERROR = "VALIDATION_ERROR"
    UNAUTHORIZED = "UNAUTHORIZED"
    FORBIDDEN = "FORBIDDEN"
    NOT_FOUND = "NOT_FOUND"
    CONFLICT = "CONFLICT"
    RATE_LIMITED = "RATE_LIMITED"
    UPSTREAM_TIMEOUT = "UPSTREAM_TIMEOUT"
    UPSTREAM_UNAVAILABLE = "UPSTREAM_UNAVAILABLE"
    INTERNAL_ERROR = "INTERNAL_ERROR"


class ErrorResponse(BaseModel):
    """HTTP 错误响应体。"""

    code: ErrorCode
    message: str
    trace_id: str
    retryable: bool = False
    details: dict[str, Any] = Field(default_factory=dict)


class ServiceError(Exception):
    """可预期的业务/基础设施异常，携带 HTTP 状态与结构化 details。

    同步 REST 由 ``register_exception_handlers`` 转为 JSON；
    流式路径在 ``stream_chat_events`` 中转为 SSE ``error`` 事件。
    """

    def __init__(
        self,
        *,
        code: ErrorCode,
        message: str,
        status_code: int,
        details: dict[str, Any] | None = None,
    ) -> None:
        """构造业务异常。

        Args:
            code: 平台错误码，与网关/BFF 约定一致。
            message: 面向调用方或运维的可读说明。
            status_code: 建议的 HTTP 状态码。
            details: 结构化附加信息（字段名、上游服务等）。
        """
        super().__init__(message)
        self.code = code
        self.message = message
        self.status_code = status_code
        self.details = details or {}

    @property
    def retryable(self) -> bool:
        """上游超时/不可用视为可重试（由调用方决定是否重试）。"""
        return self.code in {ErrorCode.UPSTREAM_TIMEOUT, ErrorCode.UPSTREAM_UNAVAILABLE}


def register_exception_handlers(app: FastAPI) -> None:
    """注册校验失败、``ServiceError`` 与兜底 500 处理器。"""
    @app.exception_handler(RequestValidationError)
    async def handle_request_validation_error(_request: Request, exc: RequestValidationError) -> JSONResponse:
        """Pydantic/FastAPI 请求体验证失败 → 400 + VALIDATION_ERROR。"""
        trace_id = getattr(_request.state, "request_context", None)
        payload = ErrorResponse(
            code=ErrorCode.VALIDATION_ERROR,
            message="request validation failed",
            trace_id=getattr(trace_id, "trace_id", "unknown"),
            retryable=False,
            details={"errors": exc.errors()},
        )
        return JSONResponse(status_code=400, content=payload.model_dump())

    @app.exception_handler(ServiceError)
    async def handle_service_error(_request: Request, exc: ServiceError) -> JSONResponse:
        """显式抛出的 ``ServiceError`` → 对应 status_code 与错误码。"""
        trace_id = getattr(_request.state, "request_context", None)
        payload = ErrorResponse(
            code=exc.code,
            message=exc.message,
            trace_id=getattr(trace_id, "trace_id", "unknown"),
            retryable=exc.retryable,
            details=exc.details,
        )
        return JSONResponse(status_code=exc.status_code, content=payload.model_dump())

    @app.exception_handler(Exception)
    async def handle_unexpected_error(_request: Request, _exc: Exception) -> JSONResponse:
        """未捕获异常兜底 → 500，不向客户端泄露堆栈。"""
        trace_id = getattr(_request.state, "request_context", None)
        payload = ErrorResponse(
            code=ErrorCode.INTERNAL_ERROR,
            message="internal server error",
            trace_id=getattr(trace_id, "trace_id", "unknown"),
            retryable=False,
            details={},
        )
        return JSONResponse(status_code=500, content=payload.model_dump())

"""统一业务错误码与 FastAPI 异常映射。"""

from enum import StrEnum
from typing import Any

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from pydantic import BaseModel, Field


class ErrorCode(StrEnum):
    """平台级错误码（与 Gateway/BFF 约定一致）。"""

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
    details: dict[str, Any] = Field(default_factory=dict)


class ServiceError(Exception):
    """可预期业务/基础设施异常。"""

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
            code: 平台错误码。
            message: 可读错误说明。
            status_code: HTTP 状态码。
            details: 结构化附加信息。
        """
        super().__init__(message)
        self.code = code
        self.message = message
        self.status_code = status_code
        self.details = details or {}


def register_exception_handlers(app: FastAPI) -> None:
    """注册校验失败、``ServiceError`` 与兜底 500 处理器。"""

    @app.exception_handler(RequestValidationError)
    async def handle_request_validation_error(_request: Request, exc: RequestValidationError) -> JSONResponse:
        """请求体验证失败 → 400。"""
        trace_id = getattr(_request.state, "request_context", None)
        payload = ErrorResponse(
            code=ErrorCode.VALIDATION_ERROR,
            message="request validation failed",
            trace_id=getattr(trace_id, "trace_id", "unknown"),
            details={"errors": exc.errors()},
        )
        return JSONResponse(status_code=400, content=payload.model_dump())

    @app.exception_handler(ServiceError)
    async def handle_service_error(_request: Request, exc: ServiceError) -> JSONResponse:
        """``ServiceError`` → 对应 status_code。"""
        trace_id = getattr(_request.state, "request_context", None)
        payload = ErrorResponse(
            code=exc.code,
            message=exc.message,
            trace_id=getattr(trace_id, "trace_id", "unknown"),
            details=exc.details,
        )
        return JSONResponse(status_code=exc.status_code, content=payload.model_dump())

    @app.exception_handler(Exception)
    async def handle_unexpected_error(_request: Request, _exc: Exception) -> JSONResponse:
        """未捕获异常 → 500。"""
        trace_id = getattr(_request.state, "request_context", None)
        payload = ErrorResponse(
            code=ErrorCode.INTERNAL_ERROR,
            message="internal server error",
            trace_id=getattr(trace_id, "trace_id", "unknown"),
            details={},
        )
        return JSONResponse(status_code=500, content=payload.model_dump())

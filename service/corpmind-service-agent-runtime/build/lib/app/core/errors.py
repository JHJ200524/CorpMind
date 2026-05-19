from enum import StrEnum
from typing import Any

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from pydantic import BaseModel, Field


class ErrorCode(StrEnum):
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
    code: ErrorCode
    message: str
    trace_id: str
    retryable: bool = False
    details: dict[str, Any] = Field(default_factory=dict)


class ServiceError(Exception):
    def __init__(
        self,
        *,
        code: ErrorCode,
        message: str,
        status_code: int,
        details: dict[str, Any] | None = None,
    ) -> None:
        super().__init__(message)
        self.code = code
        self.message = message
        self.status_code = status_code
        self.details = details or {}

    @property
    def retryable(self) -> bool:
        return self.code in {ErrorCode.UPSTREAM_TIMEOUT, ErrorCode.UPSTREAM_UNAVAILABLE}


def register_exception_handlers(app: FastAPI) -> None:
    @app.exception_handler(RequestValidationError)
    async def handle_request_validation_error(_request: Request, exc: RequestValidationError) -> JSONResponse:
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
        trace_id = getattr(_request.state, "request_context", None)
        payload = ErrorResponse(
            code=ErrorCode.INTERNAL_ERROR,
            message="internal server error",
            trace_id=getattr(trace_id, "trace_id", "unknown"),
            retryable=False,
            details={},
        )
        return JSONResponse(status_code=500, content=payload.model_dump())

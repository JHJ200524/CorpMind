"""Retrieval-Svc 进程入口（FastAPI）。"""

from fastapi import FastAPI

from app.api.routes import router
from app.core.config import get_settings
from app.core.errors import register_exception_handlers
from app.core.health import health_payload
from app.core.logging import configure_logging

settings = get_settings()
configure_logging(settings.LOG_LEVEL)

app = FastAPI(title=settings.APP_NAME)
register_exception_handlers(app)
app.include_router(router)


@app.get("/health", tags=["health"])
async def health() -> dict[str, object]:
    """存活探针：进程可响应即可。"""
    return health_payload(service=settings.APP_NAME)


@app.get("/ready", tags=["health"])
async def ready() -> dict[str, object]:
    """就绪探针：附带向量后端、LLM-Router 等子检查项。"""
    from app.core.dependencies import get_retrieval_service

    return health_payload(service=settings.APP_NAME, checks=get_retrieval_service().readiness())

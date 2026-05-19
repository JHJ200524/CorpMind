"""LLM-Router 进程入口（FastAPI）。"""

from fastapi import FastAPI

from app.api.routes import router
from app.core.dependencies import get_router_service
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
    """存活探针。"""
    return health_payload(service=settings.APP_NAME)


@app.get("/ready", tags=["health"])
async def ready() -> dict[str, object]:
    """就绪探针：各 workload 默认 Provider 是否已注册。"""
    service = get_router_service()
    return health_payload(service=settings.APP_NAME, checks=service.ready())

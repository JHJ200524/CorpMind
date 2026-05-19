"""Ingestion-Worker HTTP 侧车（健康检查）；主消费循环见 ``worker_runner``。"""

from fastapi import FastAPI

from app.api.routes import router
from app.core.config import get_settings
from app.core.errors import register_exception_handlers
from app.core.logging import configure_logging

settings = get_settings()
configure_logging(settings.LOG_LEVEL)

app = FastAPI(title=settings.APP_NAME)
register_exception_handlers(app)
app.include_router(router)

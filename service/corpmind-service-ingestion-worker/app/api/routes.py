"""Ingestion-Worker 健康检查路由。"""

from fastapi import APIRouter

from app.core.config import get_settings
from app.core.health import health_payload

router = APIRouter()
settings = get_settings()


@router.get("/health", tags=["health"])
async def health() -> dict[str, object]:
    """存活探针。"""
    return health_payload(service=settings.APP_NAME)


@router.get("/ready", tags=["health"])
async def ready() -> dict[str, object]:
    """就绪探针：上报当前后端配置（非深度探测）。"""
    return health_payload(
        service=settings.APP_NAME,
        checks={
            "worker_backend": settings.INGESTION_WORKER_BACKEND,
            "parser_backend": settings.INGESTION_PARSER_BACKEND,
            "state_backend": settings.INGESTION_STATE_BACKEND,
            "vector_backend": settings.INGESTION_VECTOR_BACKEND,
        },
    )

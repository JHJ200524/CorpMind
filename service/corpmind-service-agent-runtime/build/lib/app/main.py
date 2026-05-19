from contextlib import asynccontextmanager

from fastapi import FastAPI

from app.api.routes import router
from app.core.config import get_settings
from app.core.dependencies import get_agent_runtime_service
from app.core.errors import register_exception_handlers
from app.core.health import health_payload
from app.core.logging import configure_logging
from app.infrastructure.grpc_server import GrpcServerManager

settings = get_settings()
configure_logging(settings.LOG_LEVEL)


@asynccontextmanager
async def lifespan(app: FastAPI):
    grpc_server = GrpcServerManager(service=get_agent_runtime_service(), settings=settings)
    app.state.grpc_server = grpc_server
    await grpc_server.start()
    try:
        yield
    finally:
        await grpc_server.stop()


app = FastAPI(title=settings.APP_NAME, lifespan=lifespan)
register_exception_handlers(app)
app.include_router(router)


@app.get("/health", tags=["health"])
async def health() -> dict[str, object]:
    grpc_status = getattr(getattr(app.state, "grpc_server", None), "state", None)
    checks = {}
    if grpc_status is not None:
        checks["grpc"] = grpc_status.status
    return health_payload(service=settings.APP_NAME, checks=checks)


@app.get("/ready", tags=["health"])
async def ready() -> dict[str, object]:
    grpc_status = getattr(getattr(app.state, "grpc_server", None), "state", None)
    checks = {"agent_runtime": "ready"}
    if grpc_status is not None:
        checks["grpc"] = grpc_status.status
    return health_payload(service=settings.APP_NAME, checks=checks)

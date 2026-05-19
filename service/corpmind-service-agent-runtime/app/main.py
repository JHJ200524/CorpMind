"""Agent Runtime 进程入口（FastAPI + 可选 gRPC 生命周期）。

启动时注册全局异常处理、HTTP 路由，并在 ``lifespan`` 内按配置拉起
``AgentRuntimeService`` 对应的 gRPC 服务（``corpmind.gray`` 无关，见 ``GRPC_ENABLED``）。
"""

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
    """应用生命周期：启动/停止 gRPC Server，与 Uvicorn 进程同生共死。

    Yields:
        无；在 ``finally`` 中保证 gRPC 优雅停止（best-effort）。
    """
    # 与 HTTP 共用同一 AgentRuntimeService 单例，避免双份会话/网关状态
    grpc_server = GrpcServerManager(service=get_agent_runtime_service(), settings=settings)
    app.state.grpc_server = grpc_server
    await grpc_server.start()
    try:
        yield
    finally:
        await grpc_server.stop()


# FastAPI 应用实例：业务路由在 router，健康检查挂在 app 根路径
app = FastAPI(title=settings.APP_NAME, lifespan=lifespan)
register_exception_handlers(app)
app.include_router(router)


@app.get("/health", tags=["health"])
async def health() -> dict[str, object]:
    """存活探针：进程可响应即可，不深度探测下游。"""
    grpc_status = getattr(getattr(app.state, "grpc_server", None), "state", None)
    checks = {}
    if grpc_status is not None:
        checks["grpc"] = grpc_status.status
    return health_payload(service=settings.APP_NAME, checks=checks)


@app.get("/ready", tags=["health"])
async def ready() -> dict[str, object]:
    """就绪探针：声明运行时逻辑可用；gRPC 状态仅作附加检查项。"""
    grpc_status = getattr(getattr(app.state, "grpc_server", None), "state", None)
    checks = {"agent_runtime": "ready"}
    if grpc_status is not None:
        checks["grpc"] = grpc_status.status
    return health_payload(service=settings.APP_NAME, checks=checks)

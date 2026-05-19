"""gRPC 生成模块加载器。

从 ``app/contracts/generated`` 导入 ``rag_pb2`` / ``rag_pb2_grpc``（由仓库根 ``docs/proto/rag.proto`` 生成）。
未生成代码时 gRPC 服务以 ``missing_dependency`` 状态降级，HTTP 仍可运行。
"""

from __future__ import annotations

from dataclasses import dataclass
from importlib import import_module
from pathlib import Path
import sys
from types import ModuleType


@dataclass(frozen=True)
class GeneratedGrpcModules:
    """已加载的 Proto 生成模块句柄。"""

    rag_pb2: ModuleType
    rag_pb2_grpc: ModuleType


def load_generated_modules() -> GeneratedGrpcModules:
    """将 generated 目录加入 ``sys.path`` 并导入生成包。

    Raises:
        ImportError: 生成代码或 ``grpcio`` 未安装。
    """
    generated_dir = Path(__file__).resolve().parent / "generated"
    generated_dir_str = str(generated_dir)
    if generated_dir_str not in sys.path:
        sys.path.insert(0, generated_dir_str)
    return GeneratedGrpcModules(
        rag_pb2=import_module("app.contracts.generated.rag_pb2"),
        rag_pb2_grpc=import_module("app.contracts.generated.rag_pb2_grpc"),
    )

from __future__ import annotations

from dataclasses import dataclass
from importlib import import_module
from pathlib import Path
import sys
from types import ModuleType


@dataclass(frozen=True)
class GeneratedGrpcModules:
    rag_pb2: ModuleType
    rag_pb2_grpc: ModuleType


def load_generated_modules() -> GeneratedGrpcModules:
    generated_dir = Path(__file__).resolve().parent / "generated"
    generated_dir_str = str(generated_dir)
    if generated_dir_str not in sys.path:
        sys.path.insert(0, generated_dir_str)
    return GeneratedGrpcModules(
        rag_pb2=import_module("app.contracts.generated.rag_pb2"),
        rag_pb2_grpc=import_module("app.contracts.generated.rag_pb2_grpc"),
    )

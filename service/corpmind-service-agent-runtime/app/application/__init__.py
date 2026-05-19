"""应用层：用例编排与领域服务入口。

仅依赖 ``domain.ports`` 与 ``contracts``，禁止直接引用 FastAPI、gRPC、httpx。
"""

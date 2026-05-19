"""CorpMind Agent Runtime（RAG 问答运行时）应用包。

本服务属于 Python AI 数据面，默认端口 ``8091``（HTTP）、``9091``（gRPC，可关）。
职责：编排「检索 → 补全 → 会话状态」、对外提供 SSE 流式与同步补全，以及会话读写；
不负责网关鉴权、前端协议聚合（由 Gateway / Chat-BFF 承担）。

分层约定：
    - ``api``：FastAPI 路由与传输适配
    - ``application``：用例编排（无 HTTP/gRPC 细节）
    - ``domain``：端口（Port）抽象
    - ``infrastructure``：检索/LLM/Redis/gRPC 等适配器
    - ``contracts``：Pydantic 契约与 Proto 加载
    - ``core``：配置、依赖注入、错误、链路上下文
"""

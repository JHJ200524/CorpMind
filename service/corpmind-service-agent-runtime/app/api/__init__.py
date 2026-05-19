"""HTTP 接口层（FastAPI Router）。

将外部 REST 请求适配为 ``AgentRuntimeService`` 调用，不承载检索/模型业务规则。
调用方通常为 Chat-BFF 或内网服务，需携带 ``X-Domain-Id`` 与内部 ``Authorization``。
"""

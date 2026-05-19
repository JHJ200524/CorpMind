"""基础设施层：出站适配器（HTTP、gRPC、Redis、SSE）。

实现 ``domain.ports``，可替换为 Mock 以便单测；禁止被 ``domain`` 反向引用。
"""

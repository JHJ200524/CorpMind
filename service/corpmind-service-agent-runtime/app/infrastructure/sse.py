"""Server-Sent Events 编码实现。"""

import json

from app.contracts.schemas import SseEnvelope
from app.domain.ports import SseEventPublisher


class DefaultSseEventPublisher(SseEventPublisher):
    """标准 SSE 格式：``event`` + ``data``（JSON 单行）。"""

    def publish(self, envelope: SseEnvelope) -> bytes:
        """将信封序列化为 UTF-8 字节，符合 SSE 规范（双换行结束一条事件）。"""
        data = envelope.model_dump_json()
        # event 行使用枚举值；data 为整包 JSON，便于前端按 type 解析
        return f"event: {envelope.type}\ndata: {data}\n\n".encode("utf-8")

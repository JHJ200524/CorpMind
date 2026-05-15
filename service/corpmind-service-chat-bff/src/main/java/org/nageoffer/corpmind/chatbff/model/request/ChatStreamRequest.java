package org.nageoffer.corpmind.chatbff.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** POST /api/chat/stream 请求体：在已有会话上发起一轮用户输入并接收 SSE 流式回复。 */
@Data
public class ChatStreamRequest {

    /**
     * 会话 ID，对应 {@link SessionCreateRequest} 创建结果中的 id。
     * Agent-Runtime 据此加载历史消息与 KB 绑定关系。
     */
    @NotNull
    private Long sessionId;

    /**
     * 用户本轮输入（自然语言问题或指令）；不可为空白。
     */
    @NotBlank
    private String message;
}

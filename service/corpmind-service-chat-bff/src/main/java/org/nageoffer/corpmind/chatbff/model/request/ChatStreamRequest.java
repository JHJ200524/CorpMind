package org.nageoffer.corpmind.chatbff.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** 对话流请求体：会话 ID 与用户输入消息。 */
@Data
public class ChatStreamRequest {

    @NotNull
    private Long sessionId;

    @NotBlank
    private String message;
}

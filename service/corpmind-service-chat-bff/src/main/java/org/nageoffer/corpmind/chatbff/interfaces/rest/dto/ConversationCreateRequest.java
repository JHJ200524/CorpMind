package org.nageoffer.corpmind.chatbff.interfaces.rest.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 创建会话请求体。 */
@Data
public class ConversationCreateRequest {
    @NotNull
    private Long kbId;
    @Size(max = 255)
    private String title;
}

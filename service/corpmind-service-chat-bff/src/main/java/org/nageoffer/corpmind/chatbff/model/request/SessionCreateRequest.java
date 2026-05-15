package org.nageoffer.corpmind.chatbff.model.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** 创建会话请求：关联知识库与可选标题。 */
@Data
public class SessionCreateRequest {

    @NotNull
    private Long kbId;

    private String title;
}

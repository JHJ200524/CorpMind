package org.nageoffer.corpmind.chatbff.model.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** POST /api/sessions 请求体：在指定知识库下新建一条对话会话。 */
@Data
public class SessionCreateRequest {

    /**
     * 所属知识库主键（须为当前租户下已存在的 KB）。
     * 后续对话流 {@link ChatStreamRequest#sessionId} 将关联到本会话记录。
     */
    @NotNull
    private Long kbId;

    /**
     * 会话标题；可为 null，服务端将回落为 {@code "New Session"}。
     */
    private String title;
}

package org.nageoffer.corpmind.chatbff.model.response;

import lombok.Builder;
import lombok.Data;

/**
 * 会话 API 列表项与创建结果的视图对象。
 * <p>对应 {@link org.nageoffer.corpmind.chatbff.dal.entity.SessionEntity} 对外暴露字段子集。
 * </p>
 */
@Data
@Builder
public class SessionResponse {

    /** 会话主键，供 {@link org.nageoffer.corpmind.chatbff.model.request.ChatStreamRequest#sessionId} 引用。 */
    private Long id;

    /** 绑定的知识库 ID。 */
    private Long kbId;

    /** 会话标题。 */
    private String title;

    /** 状态码，如 ACTIVE、ARCHIVED。 */
    private String status;
}

package org.nageoffer.corpmind.chatbff.interfaces.rest.dto;

import java.time.LocalDateTime;
import lombok.Builder;
import lombok.Data;

/** 会话列表/详情视图。 */
@Data
@Builder
public class ConversationView {
    private Long sessionId;
    private Long kbId;
    private Long userId;
    private String title;
    private String status;
    private Integer messageCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

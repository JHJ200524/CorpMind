package org.nageoffer.corpmind.chatbff.interfaces.rest.dto;

import java.time.LocalDateTime;
import lombok.Builder;
import lombok.Data;

/** 会话内单轮消息（历史）视图。 */
@Data
@Builder
public class MessageView {
    private Long turnId;
    private Long sessionId;
    private Integer turnNo;
    private String userQuestion;
    private String assistantAnswer;
    private String referencesJson;
    private String tokenUsageJson;
    private String traceId;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

package org.nageoffer.corpmind.chatbff.interfaces.rest.dto;

import java.time.LocalDateTime;
import lombok.Builder;
import lombok.Data;

/** 反馈提交结果视图。 */
@Data
@Builder
public class FeedbackView {
    private Long feedbackId;
    private Long turnId;
    private Long userId;
    private Integer rating;
    private String correctionSuggestion;
    private LocalDateTime createdAt;
}

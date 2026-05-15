package org.nageoffer.corpmind.chatbff.model.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** 创建反馈请求：指向某轮对话及评分。 */
@Data
public class FeedbackCreateRequest {

    @NotNull
    private Long conversationId;

    @NotNull
    @Min(-1)
    @Max(1)
    private Integer rating;

    private String correctionSuggestion;
}

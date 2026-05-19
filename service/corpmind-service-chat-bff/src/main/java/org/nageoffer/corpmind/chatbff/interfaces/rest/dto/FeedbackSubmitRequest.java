package org.nageoffer.corpmind.chatbff.interfaces.rest.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** 提交对话反馈请求体。 */
@Data
public class FeedbackSubmitRequest {

    /** 对话轮次 ID。 */
    @NotNull
    private Long turnId;
    @NotNull
    @Min(-1)
    @Max(1)
    private Integer rating;
    private String correctionSuggestion;
}

package org.nageoffer.corpmind.chatbff.model.response;

import lombok.Builder;
import lombok.Data;

/** 用户反馈记录响应。 */
@Data
@Builder
public class FeedbackResponse {

    private Long id;

    private Long conversationId;

    private Integer rating;

    private String status;
}

package org.nageoffer.corpmind.chatbff.model.response;

import lombok.Builder;
import lombok.Data;

/**
 * 用户反馈提交成功后的响应视图。
 */
@Data
@Builder
public class FeedbackResponse {

    /** 反馈记录主键。 */
    private Long id;

    /** 被评价的对话轮次 ID。 */
    private Long conversationId;

    /** 用户评分 -1 / 0 / 1。 */
    private Integer rating;

    /** 处理状态，如 RECORDED、UNDER_REVIEW。 */
    private String status;
}

package org.nageoffer.corpmind.chatbff.model.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** POST /api/feedback 请求体：对单轮助手回复打分，可选提交纠错建议。 */
@Data
public class FeedbackCreateRequest {

    /**
     * 被评价的对话轮次 ID（conversation / message 表主键，非 sessionId）。
     */
    @NotNull
    private Long conversationId;

    /**
     * 评分：{@code -1} 点踩，{@code 0} 中性/跳过，{@code 1} 点赞。
     * 闭区间 [-1, 1]，用于质量分析与模型迭代样本筛选。
     */
    @NotNull
    @Min(-1)
    @Max(1)
    private Integer rating;

    /**
     * 用户给出的期望回答或纠错文案；可选。
     * 桩实现未持久化，生产环境可写入 feedback 表供人工审核或 RLHF。
     */
    private String correctionSuggestion;
}

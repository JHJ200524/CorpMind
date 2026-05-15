package org.nageoffer.corpmind.chatbff.dal.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 用户反馈表 {@code feedback}。
 * <p>对单轮 {@link ConversationEntity} 打分或提交纠错，用于质量分析与样本沉淀。
 */
@Data
@TableName("feedback")
@EqualsAndHashCode(callSuper = true)
public class FeedbackEntity extends BaseEntity {

    /** 被评价对话轮次主键，列名 {@code conversation_id}。 */
    @TableField("conversation_id")
    private Long conversationId;

    /** 评分：-1 点踩，0 中性，1 点赞。 */
    private Integer rating;

    /** 用户纠错或期望回答文本。 */
    private String correctionSuggestion;

    /** 扩展字段 JSON（渠道、客户端版本、标签等）。 */
    private String extraJson;
}

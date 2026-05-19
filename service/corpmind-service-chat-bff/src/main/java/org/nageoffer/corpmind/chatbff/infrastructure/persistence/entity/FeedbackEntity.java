package org.nageoffer.corpmind.chatbff.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.nageoffer.corpmind.data.entity.BaseEntity;

/**
 * 用户对单轮回答的反馈实体，对应表 {@code feedback}。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("feedback")
public class FeedbackEntity extends BaseEntity {

    /** 关联的对话轮次 ID（conversations.id）。 */
    @TableField("turn_id")
    private Long turnId;

    /** 提交反馈的用户 ID。 */
    @TableField("user_id")
    private Long userId;

    /** 评分（如 1–5）。 */
    private Integer rating;

    /** 用户纠正/改进建议。 */
    @TableField("correction_suggestion")
    private String correctionSuggestion;

    /** 扩展字段 JSON。 */
    @TableField("extra_json")
    private String extraJson;
}

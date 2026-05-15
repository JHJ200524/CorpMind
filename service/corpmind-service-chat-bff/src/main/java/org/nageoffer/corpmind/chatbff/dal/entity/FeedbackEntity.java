package org.nageoffer.corpmind.chatbff.dal.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 用户反馈表 {@code feedback} 映射。 */
@Data
@TableName("feedback")
@EqualsAndHashCode(callSuper = true)
public class FeedbackEntity extends BaseEntity {

    @TableField("conversation_id")
    private Long conversationId;

    private Integer rating;

    private String correctionSuggestion;

    private String extraJson;
}

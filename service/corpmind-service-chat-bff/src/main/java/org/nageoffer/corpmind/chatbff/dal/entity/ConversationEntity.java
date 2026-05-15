package org.nageoffer.corpmind.chatbff.dal.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 多轮对话明细表 {@code conversations} 映射（含引用、用量 JSON 等）。 */
@Data
@TableName("conversations")
@EqualsAndHashCode(callSuper = true)
public class ConversationEntity extends BaseEntity {

    @TableField("session_id")
    private Long sessionId;

    private Integer turnNo;

    private String messageRole;

    private String userQuestion;

    private String assistantAnswer;

    private String referencesJson;

    private String traceId;

    private String tokenUsageJson;
}

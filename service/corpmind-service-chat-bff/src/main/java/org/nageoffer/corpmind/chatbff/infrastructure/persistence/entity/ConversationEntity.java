package org.nageoffer.corpmind.chatbff.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.nageoffer.corpmind.data.entity.BaseEntity;

/**
 * 对话轮次（单轮问答）持久化实体，对应表 {@code conversations}。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("conversations")
public class ConversationEntity extends BaseEntity {

    /** 所属会话 ID。 */
    @TableField("session_id")
    private Long sessionId;

    /** 会话内轮次序号，从 1 递增。 */
    @TableField("turn_no")
    private Integer turnNo;

    /** 用户提问内容。 */
    @TableField("user_question")
    private String userQuestion;

    /** 助手最终回答（流式结束后落库）。 */
    @TableField("assistant_answer")
    private String assistantAnswer;

    /** 引用片段 JSON 数组。 */
    @TableField("references_json")
    private String referencesJson;

    /** 链路追踪 ID，与 Agent-Runtime 对齐。 */
    @TableField("trace_id")
    private String traceId;

    /** Token 用量或错误信息 JSON。 */
    @TableField("token_usage_json")
    private String tokenUsageJson;

    /** 轮次状态：PENDING / STREAMING / COMPLETED / FAILED / CANCELLED。 */
    private String status;
}

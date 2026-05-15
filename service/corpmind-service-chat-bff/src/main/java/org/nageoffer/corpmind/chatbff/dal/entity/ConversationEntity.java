package org.nageoffer.corpmind.chatbff.dal.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 多轮对话明细表 {@code conversations}。
 * <p>每个会话内按 {@code turnNo} 递增记录一问一答；反馈 {@link FeedbackEntity} 关联本表主键。
 */
@Data
@TableName("conversations")
@EqualsAndHashCode(callSuper = true)
public class ConversationEntity extends BaseEntity {

    /** 所属会话 ID，列名 {@code session_id}。 */
    @TableField("session_id")
    private Long sessionId;

    /** 会话内轮次序号，从 1 起单调递增。 */
    private Integer turnNo;

    /** 消息角色：如 user、assistant、system（与 OpenAI 风格对齐）。 */
    private String messageRole;

    /** 用户本轮问题原文。 */
    private String userQuestion;

    /** 助手本轮完整回复（流式结束后聚合写入）。 */
    private String assistantAnswer;

    /** RAG 引用片段 JSON 数组：文档 id、片段、得分等。 */
    private String referencesJson;

    /** 与 Agent / 网关对齐的分布式追踪 ID，对应 SSE {@code ChatStreamEvent#traceId}。 */
    private String traceId;

    /** Token 用量 JSON：prompt/completion/total 等，用于计费与监控。 */
    private String tokenUsageJson;
}

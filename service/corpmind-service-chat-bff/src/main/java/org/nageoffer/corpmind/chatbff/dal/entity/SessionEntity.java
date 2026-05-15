package org.nageoffer.corpmind.chatbff.dal.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 对话会话表 {@code sessions}。
 * <p>一条会话绑定一个知识库，下挂多轮 {@link ConversationEntity}；流式对话请求中的 sessionId 指向本表。
 */
@Data
@TableName("sessions")
@EqualsAndHashCode(callSuper = true)
public class SessionEntity extends BaseEntity {

    /** 会话归属用户，列名 {@code user_id}。 */
    @TableField("user_id")
    private Long userId;

    /** 关联知识库主键，列名 {@code kb_id}。 */
    @TableField("kb_id")
    private Long kbId;

    /** 会话标题，供列表展示。 */
    private String title;

    /** 生命周期状态，如 ACTIVE、ARCHIVED、DELETED（具体枚举由业务约定）。 */
    private String status;

    /**
     * 上下文窗口上限（轮次或 token 数，与 Agent 配置一致）。
     * 超出后可触发摘要或截断策略。
     */
    private Integer contextWindow;
}

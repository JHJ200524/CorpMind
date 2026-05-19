package org.nageoffer.corpmind.chatbff.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.nageoffer.corpmind.data.entity.BaseEntity;

/**
 * 用户会话（多轮对话容器）持久化实体，对应表 {@code sessions}。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sessions")
public class SessionEntity extends BaseEntity {

    /** 会话所属用户 ID。 */
    @TableField("user_id")
    private Long userId;

    /** 绑定的知识库 ID。 */
    @TableField("kb_id")
    private Long kbId;

    /** 会话标题（展示用）。 */
    private String title;

    /** 会话状态：ACTIVE / DELETED 等。 */
    private String status;

    /** 上下文窗口轮数配置。 */
    @TableField("context_window")
    private Integer contextWindow;

    /** 已完成的最后一轮 turn_no。 */
    @TableField("last_turn_no")
    private Integer lastTurnNo;
}

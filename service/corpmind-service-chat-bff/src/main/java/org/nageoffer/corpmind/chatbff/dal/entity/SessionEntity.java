package org.nageoffer.corpmind.chatbff.dal.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 对话会话表 {@code sessions} 映射。 */
@Data
@TableName("sessions")
@EqualsAndHashCode(callSuper = true)
public class SessionEntity extends BaseEntity {

    @TableField("user_id")
    private Long userId;

    @TableField("kb_id")
    private Long kbId;

    private String title;

    private String status;

    private Integer contextWindow;
}

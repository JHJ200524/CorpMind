package org.nageoffer.corpmind.chatbff.dal.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 审计日志表 {@code audit_logs} 映射。 */
@Data
@TableName("audit_logs")
@EqualsAndHashCode(callSuper = true)
public class AuditLogEntity extends BaseEntity {

    @TableField("user_id")
    private Long userId;

    private String action;

    private String resourceType;

    private String resourceId;

    private String result;

    private String detailJson;

    private String traceId;
}

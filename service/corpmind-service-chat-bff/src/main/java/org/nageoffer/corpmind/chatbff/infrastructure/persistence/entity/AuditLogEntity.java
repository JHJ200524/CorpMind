package org.nageoffer.corpmind.chatbff.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.nageoffer.corpmind.data.entity.BaseEntity;

/**
 * 管理操作审计日志实体，对应表 {@code audit_logs}。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("audit_logs")
public class AuditLogEntity extends BaseEntity {

    /** 操作人用户 ID。 */
    @TableField("user_id")
    private Long userId;

    /** 动作编码，如 CREATE_KB。 */
    private String action;

    /** 资源类型。 */
    @TableField("resource_type")
    private String resourceType;

    /** 资源 ID（字符串以兼容多种主键）。 */
    @TableField("resource_id")
    private String resourceId;

    /** 操作结果：SUCCESS / FAILURE。 */
    private String result;

    /** 详情 JSON。 */
    @TableField("detail_json")
    private String detailJson;

    /** 链路追踪 ID。 */
    @TableField("trace_id")
    private String traceId;

    /** 客户端 IP。 */
    @TableField("ip_address")
    private String ipAddress;

    /** User-Agent。 */
    @TableField("user_agent")
    private String userAgent;
}

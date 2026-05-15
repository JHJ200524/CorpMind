package org.nageoffer.corpmind.chatbff.dal.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 审计日志表 {@code audit_logs}。
 * <p>记录敏感操作（创建 KB、删除文档、导出会话等），满足合规与问题追溯。
 */
@Data
@TableName("audit_logs")
@EqualsAndHashCode(callSuper = true)
public class AuditLogEntity extends BaseEntity {

    /** 操作发起人用户 ID，列名 {@code user_id}。 */
    @TableField("user_id")
    private Long userId;

    /** 动作动词，如 CREATE_KB、DELETE_DOCUMENT、STREAM_CHAT。 */
    private String action;

    /** 资源类型，如 KNOWLEDGE_BASE、SESSION、DOCUMENT。 */
    private String resourceType;

    /** 资源标识（通常为业务主键字符串）。 */
    private String resourceId;

    /** 操作结果：SUCCESS、FAILURE 等。 */
    private String result;

    /** 详情 JSON：错误码、请求摘要、前后快照等。 */
    private String detailJson;

    /** 关联请求的 traceId，便于与链路追踪系统关联。 */
    private String traceId;
}

package org.nageoffer.corpmind.data.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 多租户持久化实体公共字段：主键、域 ID 与审计时间戳。
 * <p>插入/更新时由 {@link org.nageoffer.corpmind.data.config.DomainAuditMetaObjectHandler} 自动填充。
 * </p>
 */
@Data
public abstract class BaseEntity {

    /** 主键，数据库自增。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 租户/业务域 ID，配合 RLS。 */
    @TableField("domain_id")
    private Long domainId;

    /** 创建时间。 */
    @TableField("created_at")
    private LocalDateTime createdAt;

    /** 最后更新时间。 */
    @TableField("updated_at")
    private LocalDateTime updatedAt;
}

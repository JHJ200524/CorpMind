package org.nageoffer.corpmind.ingestionorch.dal.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * 入库编排域持久化实体的公共基类。
 * <p>
 * 统一主键、租户隔离字段与审计时间，供 MyBatis-Plus 映射与多租户插件使用。
 * </p>
 */
@Data
public abstract class BaseEntity {

    /** 数据库自增主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 租户标识，与网关/用户上下文中的 tenant 对齐。 */
    private Long tenantId;

    /** 记录创建时间，列名 {@code created_at}。 */
    @TableField("created_at")
    private LocalDateTime createdAt;

    /** 记录最后更新时间，列名 {@code updated_at}。 */
    @TableField("updated_at")
    private LocalDateTime updatedAt;
}

package org.nageoffer.corpmind.chatbff.dal.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import java.time.LocalDateTime;
import lombok.Data;

/**
 * Chat-BFF 持久化实体公共基类。
 * <p>对应各业务表均具备的审计与多租户列；子类通过 {@link com.baomidou.mybatisplus.annotation.TableName} 绑定表名。
 */
@Data
public abstract class BaseEntity {

    /** 自增主键，由数据库生成（{@link IdType#AUTO}）。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 租户 ID，与网关 / {@code UserContext} 一致。
     * 启用多租户插件后写入与查询条件自动带上该列。
     */
    private Long tenantId;

    /** 记录创建时间，列名 {@code created_at}。 */
    @TableField("created_at")
    private LocalDateTime createdAt;

    /** 记录最后更新时间，列名 {@code updated_at}。 */
    @TableField("updated_at")
    private LocalDateTime updatedAt;
}

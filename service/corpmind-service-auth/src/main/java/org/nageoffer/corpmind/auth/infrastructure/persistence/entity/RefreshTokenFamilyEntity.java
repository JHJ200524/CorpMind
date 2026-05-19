package org.nageoffer.corpmind.auth.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.nageoffer.corpmind.data.entity.BaseEntity;

@Data
@TableName("auth_refresh_token_families")
@EqualsAndHashCode(callSuper = true)
public class RefreshTokenFamilyEntity extends BaseEntity {

    @TableField("family_id")
    private String familyId;

    @TableField("user_id")
    private Long userId;

    @TableField("client_id")
    private String clientId;

    @TableField("device_hash")
    private String deviceHash;

    private String status;

    @TableField("revoked_reason")
    private String revokedReason;

    @TableField("expires_at")
    private LocalDateTime expiresAt;

    @TableField("last_rotated_at")
    private LocalDateTime lastRotatedAt;
}

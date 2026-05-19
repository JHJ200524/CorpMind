package org.nageoffer.corpmind.auth.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.nageoffer.corpmind.data.entity.BaseEntity;

@Data
@TableName("auth_refresh_tokens")
@EqualsAndHashCode(callSuper = true)
public class RefreshTokenEntity extends BaseEntity {

    @TableField("token_id")
    private String tokenId;

    @TableField("family_id")
    private String familyId;

    @TableField("user_id")
    private Long userId;

    @TableField("token_hash")
    private String tokenHash;

    @TableField("parent_token_id")
    private String parentTokenId;

    @TableField("access_jti")
    private String accessJti;

    @TableField("token_version")
    private Long tokenVersion;

    private String status;

    @TableField("access_expires_at")
    private LocalDateTime accessExpiresAt;

    @TableField("expires_at")
    private LocalDateTime expiresAt;

    @TableField("used_at")
    private LocalDateTime usedAt;

    @TableField("revoked_at")
    private LocalDateTime revokedAt;
}

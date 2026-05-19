package org.nageoffer.corpmind.auth.domain.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 认证领域用户聚合（含密码凭证与角色快照）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
public class AuthUser {

    /** 用户主键。 */
    Long id;

    /** 租户 ID。 */
    Long domainId;

    /** 登录名（租户内唯一）。 */
    String username;

    String displayName;

    String email;

    String avatarUrl;

    String deptId;

    /** 如 ACTIVE / DISABLED。 */
    String userStatus;

    /** 密码凭证状态，如 ACTIVE。 */
    String passwordCredentialStatus;

    /** 已编码的密码哈希（BCrypt 等）。 */
    String passwordHash;

    /** 用于批量失效 access 的版本号。 */
    Long tokenVersion;

    Instant createdAt;

    @Builder.Default
    List<String> roleCodes = new ArrayList<>();

    /** @return 用户账户是否可用。 */
    public boolean isActive() {
        return "ACTIVE".equalsIgnoreCase(userStatus);
    }

    /** @return 密码登录凭证是否有效。 */
    public boolean hasActivePasswordCredential() {
        return "ACTIVE".equalsIgnoreCase(passwordCredentialStatus);
    }

    /** @return 写入 JWT 的 tokenVersion，null 视为 0。 */
    public long effectiveTokenVersion() {
        return tokenVersion == null ? 0L : tokenVersion;
    }

    /** @return 填充角色后的同一实例（便于链式调用）。 */
    public AuthUser withRoleCodes(List<String> newRoleCodes) {
        this.roleCodes = new ArrayList<>(newRoleCodes);
        return this;
    }
}

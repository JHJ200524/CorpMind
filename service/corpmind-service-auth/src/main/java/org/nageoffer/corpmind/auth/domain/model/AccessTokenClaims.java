package org.nageoffer.corpmind.auth.domain.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccessTokenClaims {

    Long userId;

    String username;

    String displayName;

    Long domainId;

    String deptId;

    @Builder.Default
    List<String> roleCodes = new ArrayList<>();

    Long tokenVersion;

    String jti;

    Instant issuedAt;

    Instant expiresAt;

    String email;

    String avatarUrl;

    Instant createdAt;

    public String subject() {
        return String.valueOf(userId);
    }
}

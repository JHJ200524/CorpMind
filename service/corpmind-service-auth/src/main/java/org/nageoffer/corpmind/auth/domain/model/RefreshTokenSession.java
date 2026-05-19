package org.nageoffer.corpmind.auth.domain.model;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
public class RefreshTokenSession {

    Long domainId;

    String tokenId;

    String familyId;

    Long userId;

    String tokenHash;

    String parentTokenId;

    String accessJti;

    Long tokenVersion;

    String status;

    Instant accessExpiresAt;

    Instant expiresAt;

    Instant usedAt;

    Instant revokedAt;

    String familyStatus;

    String familyRevokedReason;

    Instant familyExpiresAt;

    String clientId;

    String deviceHash;

    Instant lastRotatedAt;

    public boolean isActive() {
        return "ACTIVE".equalsIgnoreCase(status);
    }

    public boolean isUsed() {
        return "USED".equalsIgnoreCase(status);
    }

    public boolean isRevoked() {
        return "REVOKED".equalsIgnoreCase(status);
    }

    public boolean isFamilyRevoked() {
        return familyStatus != null && !"ACTIVE".equalsIgnoreCase(familyStatus);
    }

    public boolean isExpired(Instant now) {
        return expiresAt != null && now.isAfter(expiresAt);
    }

    public boolean isFamilyExpired(Instant now) {
        return familyExpiresAt != null && now.isAfter(familyExpiresAt);
    }
}

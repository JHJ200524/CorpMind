package org.nageoffer.corpmind.auth.infrastructure.persistence.model;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class RefreshTokenRow {

    private Long domainId;

    private String tokenId;

    private String familyId;

    private Long userId;

    private String tokenHash;

    private String parentTokenId;

    private String accessJti;

    private Long tokenVersion;

    private String status;

    private LocalDateTime accessExpiresAt;

    private LocalDateTime expiresAt;

    private LocalDateTime usedAt;

    private LocalDateTime revokedAt;

    private String familyStatus;

    private String familyRevokedReason;

    private LocalDateTime familyExpiresAt;

    private String clientId;

    private String deviceHash;

    private LocalDateTime lastRotatedAt;
}

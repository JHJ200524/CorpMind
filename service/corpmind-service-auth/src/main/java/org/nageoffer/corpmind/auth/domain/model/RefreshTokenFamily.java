package org.nageoffer.corpmind.auth.domain.model;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RefreshTokenFamily {

    Long domainId;

    String familyId;

    Long userId;

    String clientId;

    String deviceHash;

    String status;

    String revokedReason;

    Instant expiresAt;

    Instant lastRotatedAt;
}

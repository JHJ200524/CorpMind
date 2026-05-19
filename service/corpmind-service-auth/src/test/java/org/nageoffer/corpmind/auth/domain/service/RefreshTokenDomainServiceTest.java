package org.nageoffer.corpmind.auth.domain.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.nageoffer.corpmind.auth.domain.model.RefreshTokenSession;

class RefreshTokenDomainServiceTest {

    private final RefreshTokenDomainService domainService = new RefreshTokenDomainService();

    @Test
    void shouldAllowRotationForActiveRefreshToken() {
        RefreshTokenDecision decision = domainService.evaluate(activeSession(), Instant.parse("2026-05-18T04:00:00Z"));

        assertEquals(RefreshTokenDecision.Action.ROTATE, decision.action());
    }

    @Test
    void shouldRevokeFamilyWhenUsedRefreshTokenIsReplayed() {
        RefreshTokenSession session = activeSession();
        session.setStatus("USED");

        RefreshTokenDecision decision = domainService.evaluate(session, Instant.parse("2026-05-18T04:00:00Z"));

        assertEquals(RefreshTokenDecision.Action.REVOKE_FAMILY, decision.action());
    }

    @Test
    void shouldRejectExpiredRefreshToken() {
        RefreshTokenSession session = activeSession();
        session.setExpiresAt(Instant.parse("2026-05-18T03:59:59Z"));

        RefreshTokenDecision decision = domainService.evaluate(session, Instant.parse("2026-05-18T04:00:00Z"));

        assertEquals(RefreshTokenDecision.Action.REJECT, decision.action());
    }

    private RefreshTokenSession activeSession() {
        return RefreshTokenSession.builder()
                .domainId(1L)
                .tokenId("token-1")
                .familyId("family-1")
                .userId(1001L)
                .tokenHash("hash")
                .status("ACTIVE")
                .familyStatus("ACTIVE")
                .expiresAt(Instant.parse("2026-06-18T04:00:00Z"))
                .familyExpiresAt(Instant.parse("2026-06-18T04:00:00Z"))
                .build();
    }
}

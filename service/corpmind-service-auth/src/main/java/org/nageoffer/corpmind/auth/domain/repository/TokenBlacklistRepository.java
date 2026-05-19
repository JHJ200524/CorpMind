package org.nageoffer.corpmind.auth.domain.repository;

import java.time.Instant;

public interface TokenBlacklistRepository {

    void blacklist(String jti, Instant expiresAt);

    boolean isBlacklisted(String jti);
}

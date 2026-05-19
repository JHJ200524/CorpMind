package org.nageoffer.corpmind.auth.domain.repository;

import java.time.Instant;
import java.util.Optional;
import org.nageoffer.corpmind.auth.domain.model.RefreshTokenFamily;
import org.nageoffer.corpmind.auth.domain.model.RefreshTokenSession;

/**
 * Refresh 令牌家族与会话持久化端口。
 */
public interface RefreshTokenRepository {

    void saveFamily(RefreshTokenFamily family);

    void saveToken(RefreshTokenSession tokenSession);

    Optional<RefreshTokenSession> findActiveTokenByHash(Long domainId, String tokenHash);

    /** 按哈希查找会话（含已使用，用于 refresh 轮换判定）。 */
    Optional<RefreshTokenSession> findTokenByHash(Long domainId, String tokenHash);

    void markUsed(Long domainId, String tokenId, Instant usedAt);

    void revokeFamily(Long domainId, String familyId, String reason, Instant revokedAt);

    void revokeToken(Long domainId, String tokenId, Instant revokedAt);

    void touchFamilyRotation(Long domainId, String familyId, Instant rotatedAt);
}

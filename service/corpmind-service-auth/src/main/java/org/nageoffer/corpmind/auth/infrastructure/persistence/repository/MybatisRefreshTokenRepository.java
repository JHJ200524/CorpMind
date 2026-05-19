package org.nageoffer.corpmind.auth.infrastructure.persistence.repository;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.nageoffer.corpmind.auth.domain.model.RefreshTokenFamily;
import org.nageoffer.corpmind.auth.domain.model.RefreshTokenSession;
import org.nageoffer.corpmind.auth.domain.repository.RefreshTokenRepository;
import org.nageoffer.corpmind.auth.infrastructure.persistence.entity.RefreshTokenEntity;
import org.nageoffer.corpmind.auth.infrastructure.persistence.entity.RefreshTokenFamilyEntity;
import org.nageoffer.corpmind.auth.infrastructure.persistence.mapper.RefreshTokenFamilyMapper;
import org.nageoffer.corpmind.auth.infrastructure.persistence.mapper.RefreshTokenMapper;
import org.nageoffer.corpmind.auth.infrastructure.persistence.model.RefreshTokenRow;
import org.springframework.stereotype.Repository;

@Repository
public class MybatisRefreshTokenRepository implements RefreshTokenRepository {

    private final RefreshTokenFamilyMapper familyMapper;
    private final RefreshTokenMapper tokenMapper;

    public MybatisRefreshTokenRepository(RefreshTokenFamilyMapper familyMapper,
                                         RefreshTokenMapper tokenMapper) {
        this.familyMapper = familyMapper;
        this.tokenMapper = tokenMapper;
    }

    @Override
    public void saveFamily(RefreshTokenFamily family) {
        RefreshTokenFamilyEntity entity = new RefreshTokenFamilyEntity();
        entity.setDomainId(family.getDomainId());
        entity.setFamilyId(family.getFamilyId());
        entity.setUserId(family.getUserId());
        entity.setClientId(family.getClientId());
        entity.setDeviceHash(family.getDeviceHash());
        entity.setStatus(family.getStatus());
        entity.setRevokedReason(family.getRevokedReason());
        entity.setExpiresAt(toLocalDateTime(family.getExpiresAt()));
        entity.setLastRotatedAt(toLocalDateTime(family.getLastRotatedAt()));
        familyMapper.insert(entity);
    }

    @Override
    public void saveToken(RefreshTokenSession tokenSession) {
        RefreshTokenEntity entity = new RefreshTokenEntity();
        entity.setDomainId(tokenSession.getDomainId());
        entity.setTokenId(tokenSession.getTokenId());
        entity.setFamilyId(tokenSession.getFamilyId());
        entity.setUserId(tokenSession.getUserId());
        entity.setTokenHash(tokenSession.getTokenHash());
        entity.setParentTokenId(tokenSession.getParentTokenId());
        entity.setAccessJti(tokenSession.getAccessJti());
        entity.setTokenVersion(tokenSession.getTokenVersion());
        entity.setStatus(tokenSession.getStatus());
        entity.setAccessExpiresAt(toLocalDateTime(tokenSession.getAccessExpiresAt()));
        entity.setExpiresAt(toLocalDateTime(tokenSession.getExpiresAt()));
        entity.setUsedAt(toLocalDateTime(tokenSession.getUsedAt()));
        entity.setRevokedAt(toLocalDateTime(tokenSession.getRevokedAt()));
        tokenMapper.insert(entity);
    }

    @Override
    public Optional<RefreshTokenSession> findActiveTokenByHash(Long domainId, String tokenHash) {
        return Optional.ofNullable(tokenMapper.selectActiveByHash(domainId, tokenHash)).map(this::toDomain);
    }

    @Override
    public Optional<RefreshTokenSession> findTokenByHash(Long domainId, String tokenHash) {
        return Optional.ofNullable(tokenMapper.selectByHash(domainId, tokenHash)).map(this::toDomain);
    }

    @Override
    public void markUsed(Long domainId, String tokenId, Instant usedAt) {
        tokenMapper.markUsed(domainId, tokenId, toLocalDateTime(usedAt));
    }

    @Override
    public void revokeFamily(Long domainId, String familyId, String reason, Instant revokedAt) {
        LocalDateTime timestamp = toLocalDateTime(revokedAt);
        familyMapper.revokeFamily(domainId, familyId, reason, timestamp);
        tokenMapper.revokeFamilyTokens(domainId, familyId, timestamp);
    }

    @Override
    public void revokeToken(Long domainId, String tokenId, Instant revokedAt) {
        tokenMapper.revokeToken(domainId, tokenId, toLocalDateTime(revokedAt));
    }

    @Override
    public void touchFamilyRotation(Long domainId, String familyId, Instant rotatedAt) {
        familyMapper.touchRotation(domainId, familyId, toLocalDateTime(rotatedAt));
    }

    private RefreshTokenSession toDomain(RefreshTokenRow row) {
        return RefreshTokenSession.builder()
                .domainId(row.getDomainId())
                .tokenId(row.getTokenId())
                .familyId(row.getFamilyId())
                .userId(row.getUserId())
                .tokenHash(row.getTokenHash())
                .parentTokenId(row.getParentTokenId())
                .accessJti(row.getAccessJti())
                .tokenVersion(row.getTokenVersion())
                .status(row.getStatus())
                .accessExpiresAt(toInstant(row.getAccessExpiresAt()))
                .expiresAt(toInstant(row.getExpiresAt()))
                .usedAt(toInstant(row.getUsedAt()))
                .revokedAt(toInstant(row.getRevokedAt()))
                .familyStatus(row.getFamilyStatus())
                .familyRevokedReason(row.getFamilyRevokedReason())
                .familyExpiresAt(toInstant(row.getFamilyExpiresAt()))
                .clientId(row.getClientId())
                .deviceHash(row.getDeviceHash())
                .lastRotatedAt(toInstant(row.getLastRotatedAt()))
                .build();
    }

    private LocalDateTime toLocalDateTime(Instant instant) {
        return instant == null ? null : LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private Instant toInstant(LocalDateTime localDateTime) {
        return localDateTime == null ? null : localDateTime.toInstant(ZoneOffset.UTC);
    }
}

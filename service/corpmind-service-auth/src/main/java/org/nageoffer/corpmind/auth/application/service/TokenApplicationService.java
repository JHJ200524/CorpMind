package org.nageoffer.corpmind.auth.application.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.nageoffer.corpmind.auth.application.dto.GeneratedRefreshToken;
import org.nageoffer.corpmind.auth.application.dto.IssuedAccessToken;
import org.nageoffer.corpmind.auth.config.AuthServiceProperties;
import org.nageoffer.corpmind.auth.domain.error.AuthErrorCode;
import org.nageoffer.corpmind.auth.domain.model.AccessTokenClaims;
import org.nageoffer.corpmind.auth.domain.model.AuthUser;
import org.nageoffer.corpmind.auth.domain.port.AccessTokenCodec;
import org.nageoffer.corpmind.auth.domain.port.RefreshTokenHasher;
import org.nageoffer.corpmind.auth.domain.repository.TokenBlacklistRepository;
import org.nageoffer.corpmind.convention.exception.ClientException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 令牌技术能力：JWT 签发/校验、refresh 生成与哈希、黑名单与配置读取。
 */
@Service
public class TokenApplicationService {

    private final AuthServiceProperties properties;
    private final AccessTokenCodec accessTokenCodec;
    private final RefreshTokenHasher refreshTokenHasher;
    private final TokenBlacklistRepository tokenBlacklistRepository;
    private final Clock clock;

    public TokenApplicationService(AuthServiceProperties properties,
                                   AccessTokenCodec accessTokenCodec,
                                   RefreshTokenHasher refreshTokenHasher,
                                   TokenBlacklistRepository tokenBlacklistRepository,
                                   Clock clock) {
        this.properties = properties;
        this.accessTokenCodec = accessTokenCodec;
        this.refreshTokenHasher = refreshTokenHasher;
        this.tokenBlacklistRepository = tokenBlacklistRepository;
        this.clock = clock;
    }

    /**
     * <p><b>方法职责：</b>为用户签发新的 access JWT 及内存中的 claims 快照。</p>
     * <p><b>执行链路：</b>Clock 取 now → 组装 {@link AccessTokenClaims} → {@link AccessTokenCodec#issue}。</p>
     * <p><b>异常兜底：</b>编解码器异常向上抛。</p>
     * <p><b>返回含义：</b>{@link IssuedAccessToken} 含 compact token 与 claims。</p>
     */
    public IssuedAccessToken issueAccessToken(AuthUser authUser) {
        Instant now = clock.instant();
        AccessTokenClaims claims = AccessTokenClaims.builder()
                .userId(authUser.getId())
                .username(authUser.getUsername())
                .displayName(authUser.getDisplayName())
                .domainId(authUser.getDomainId())
                .deptId(authUser.getDeptId())
                .roleCodes(List.copyOf(authUser.getRoleCodes()))
                .tokenVersion(authUser.effectiveTokenVersion())
                .jti(UUID.randomUUID().toString())
                .issuedAt(now)
                .expiresAt(now.plus(properties.getJwt().getAccessTokenTtl()))
                .email(authUser.getEmail())
                .avatarUrl(authUser.getAvatarUrl())
                .createdAt(authUser.getCreatedAt())
                .build();
        return new IssuedAccessToken(accessTokenCodec.issue(claims), claims);
    }

    /**
     * <p><b>方法职责：</b>校验 access 令牌签名、有效期及黑名单状态。</p>
     * <p><b>执行链路：</b>非空校验 → {@link AccessTokenCodec#parse} → {@link TokenBlacklistRepository#isBlacklisted}。</p>
     * <p><b>异常兜底：</b>空令牌/黑名单/解析失败 → {@link AuthErrorCode#ACCESS_TOKEN_INVALID} 或 EXPIRED。</p>
     * <p><b>返回含义：</b>可信 {@link AccessTokenClaims}。</p>
     */
    public AccessTokenClaims verifyAccessToken(String accessToken) {
        if (!StringUtils.hasText(accessToken)) {
            throw new ClientException(AuthErrorCode.ACCESS_TOKEN_INVALID);
        }
        AccessTokenClaims claims = accessTokenCodec.parse(accessToken);
        if (tokenBlacklistRepository.isBlacklisted(claims.getJti())) {
            throw new ClientException(AuthErrorCode.ACCESS_TOKEN_INVALID);
        }
        return claims;
    }

    /**
     * <p><b>方法职责：</b>生成新的 refresh 明文、存储用 hash 与过期时间。</p>
     * <p><b>执行链路：</b>TTL 自配置 → UUID tokenId → 随机 rawToken → {@link RefreshTokenHasher#hash}。</p>
     * <p><b>异常兜底：</b>无。</p>
     * <p><b>返回含义：</b>{@link GeneratedRefreshToken}；raw 仅返回客户端一次。</p>
     */
    public GeneratedRefreshToken generateRefreshToken() {
        Instant expiresAt = clock.instant().plus(properties.getRefreshToken().getTtl());
        String tokenId = UUID.randomUUID().toString();
        String rawToken = UUID.randomUUID() + "." + sha256Hex(UUID.randomUUID().toString());
        return new GeneratedRefreshToken(tokenId, rawToken, refreshTokenHasher.hash(rawToken), expiresAt);
    }

    /**
     * <p><b>方法职责：</b>将客户端提交的 refresh 转为库表查询用哈希。</p>
     * <p><b>异常兜底：</b>空白 → {@link AuthErrorCode#REFRESH_TOKEN_INVALID}。</p>
     * <p><b>返回含义：</b>与持久化一致的 hash 字符串。</p>
     */
    public String hashRefreshToken(String rawToken) {
        if (!StringUtils.hasText(rawToken)) {
            throw new ClientException(AuthErrorCode.REFRESH_TOKEN_INVALID);
        }
        return refreshTokenHasher.hash(rawToken);
    }

    /**
     * <p><b>方法职责：</b>登出后将 access jti 写入黑名单直至原过期时间。</p>
     * <p><b>返回含义：</b>void。</p>
     */
    public void blacklistAccessToken(AccessTokenClaims claims) {
        tokenBlacklistRepository.blacklist(claims.getJti(), claims.getExpiresAt());
    }

    public String defaultClientId() {
        return properties.getRefreshToken().getDefaultClientId();
    }

    public String defaultDeviceHash() {
        return sha256Hex(properties.getRefreshToken().getDefaultDeviceId());
    }

    public long accessTokenExpiresInSeconds() {
        return properties.getJwt().getAccessTokenTtl().toSeconds();
    }

    public Long defaultDomainId() {
        return properties.getDefaultDomainId();
    }

    public Instant now() {
        return clock.instant();
    }

    private String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }
}

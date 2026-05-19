package org.nageoffer.corpmind.auth.infrastructure.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import javax.crypto.SecretKey;
import org.nageoffer.corpmind.auth.config.AuthServiceProperties;
import org.nageoffer.corpmind.auth.domain.error.AuthErrorCode;
import org.nageoffer.corpmind.auth.domain.model.AccessTokenClaims;
import org.nageoffer.corpmind.auth.domain.port.AccessTokenCodec;
import org.nageoffer.corpmind.convention.exception.ClientException;
import org.springframework.stereotype.Component;

/**
 * 基于 JJWT 的 {@link AccessTokenCodec} 实现（HMAC-SHA）。
 */
@Component
public class JjwtAccessTokenCodec implements AccessTokenCodec {

    private static final String CLAIM_DOMAIN_ID = "domainId";
    private static final String CLAIM_DISPLAY_NAME = "displayName";
    private static final String CLAIM_DEPT_ID = "deptId";
    private static final String CLAIM_ROLES = "roles";
    private static final String CLAIM_TOKEN_VERSION = "tokenVersion";
    private static final String CLAIM_EMAIL = "email";
    private static final String CLAIM_AVATAR_URL = "avatarUrl";
    private static final String CLAIM_CREATED_AT = "createdAt";

    private final AuthServiceProperties properties;
    private final SecretKey secretKey;

    public JjwtAccessTokenCodec(AuthServiceProperties properties) {
        this.properties = properties;
        this.secretKey = Keys.hmacShaKeyFor(properties.getJwt().getSecret().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * <p><b>方法职责：</b>将领域 claims 编码为 signed JWT 字符串。</p>
     * <p><b>执行链路：</b>Jwts.builder 写入 subject/自定义 claim/iat/exp → signWith。</p>
     * <p><b>返回含义：</b>compact JWT。</p>
     */
    @Override
    public String issue(AccessTokenClaims claims) {
        return Jwts.builder()
                .issuer(properties.getJwt().getIssuer())
                .subject(claims.subject())
                .claim("username", claims.getUsername())
                .claim(CLAIM_DISPLAY_NAME, claims.getDisplayName())
                .claim(CLAIM_DOMAIN_ID, claims.getDomainId())
                .claim(CLAIM_DEPT_ID, claims.getDeptId())
                .claim(CLAIM_ROLES, claims.getRoleCodes())
                .claim(CLAIM_TOKEN_VERSION, claims.getTokenVersion())
                .claim(CLAIM_EMAIL, claims.getEmail())
                .claim(CLAIM_AVATAR_URL, claims.getAvatarUrl())
                .claim(CLAIM_CREATED_AT, claims.getCreatedAt() == null ? null : claims.getCreatedAt().toEpochMilli())
                .id(claims.getJti())
                .issuedAt(Date.from(claims.getIssuedAt()))
                .expiration(Date.from(claims.getExpiresAt()))
                .signWith(secretKey)
                .compact();
    }

    /**
     * <p><b>方法职责：</b>验签并解析 JWT 为 {@link AccessTokenClaims}。</p>
     * <p><b>执行链路：</b>parser requireIssuer + verifyWith → 映射 claim 字段。</p>
     * <p><b>异常兜底：</b>过期 → {@link AuthErrorCode#ACCESS_TOKEN_EXPIRED}；其它 JwtException → INVALID。</p>
     * <p><b>返回含义：</b>解析后的 claims（不含黑名单检查，由 {@link org.nageoffer.corpmind.auth.application.service.TokenApplicationService} 完成）。</p>
     */
    @Override
    public AccessTokenClaims parse(String token) {
        try {
            Claims claims = Jwts.parser()
                    .requireIssuer(properties.getJwt().getIssuer())
                    .verifyWith(secretKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            List<String> roleCodes = new ArrayList<>();
            Object rawRoles = claims.get(CLAIM_ROLES);
            if (rawRoles instanceof List<?> roles) {
                for (Object role : roles) {
                    roleCodes.add(String.valueOf(role));
                }
            }
            Long createdAtEpoch = claims.get(CLAIM_CREATED_AT, Long.class);
            return AccessTokenClaims.builder()
                    .userId(Long.valueOf(claims.getSubject()))
                    .username(claims.get("username", String.class))
                    .displayName(claims.get(CLAIM_DISPLAY_NAME, String.class))
                    .domainId(claims.get(CLAIM_DOMAIN_ID, Long.class))
                    .deptId(claims.get(CLAIM_DEPT_ID, String.class))
                    .roleCodes(roleCodes)
                    .tokenVersion(claims.get(CLAIM_TOKEN_VERSION, Long.class))
                    .jti(claims.getId())
                    .issuedAt(claims.getIssuedAt().toInstant())
                    .expiresAt(claims.getExpiration().toInstant())
                    .email(claims.get(CLAIM_EMAIL, String.class))
                    .avatarUrl(claims.get(CLAIM_AVATAR_URL, String.class))
                    .createdAt(createdAtEpoch == null ? null : Instant.ofEpochMilli(createdAtEpoch))
                    .build();
        } catch (ExpiredJwtException exception) {
            throw new ClientException(AuthErrorCode.ACCESS_TOKEN_EXPIRED);
        } catch (JwtException | IllegalArgumentException exception) {
            throw new ClientException(AuthErrorCode.ACCESS_TOKEN_INVALID);
        }
    }
}

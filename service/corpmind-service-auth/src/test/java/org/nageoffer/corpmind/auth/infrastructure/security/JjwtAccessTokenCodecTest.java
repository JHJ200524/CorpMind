package org.nageoffer.corpmind.auth.infrastructure.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.nageoffer.corpmind.auth.config.AuthServiceProperties;
import org.nageoffer.corpmind.auth.domain.model.AccessTokenClaims;
import org.nageoffer.corpmind.convention.exception.ClientException;

class JjwtAccessTokenCodecTest {

    @Test
    void shouldRoundTripClaims() {
        JjwtAccessTokenCodec codec = new JjwtAccessTokenCodec(properties());
        AccessTokenClaims claims = AccessTokenClaims.builder()
                .userId(1001L)
                .username("admin")
                .displayName("CorpMind Admin")
                .domainId(1L)
                .deptId("dept-admin")
                .roleCodes(List.of("SYSTEM_ADMIN", "USER"))
                .tokenVersion(1L)
                .jti("jti-1")
                .issuedAt(Instant.parse("2026-05-18T04:00:00Z"))
                .expiresAt(Instant.parse("2026-05-18T06:00:00Z"))
                .email("admin@corpmind.local")
                .createdAt(Instant.parse("2026-05-01T00:00:00Z"))
                .build();

        AccessTokenClaims parsed = codec.parse(codec.issue(claims));

        assertEquals(claims.getUserId(), parsed.getUserId());
        assertEquals(claims.getRoleCodes(), parsed.getRoleCodes());
        assertEquals(claims.getJti(), parsed.getJti());
    }

    @Test
    void shouldRejectInvalidIssuer() {
        AuthServiceProperties properties = properties();
        String token = Jwts.builder()
                .issuer("other-service")
                .subject("1001")
                .claim("username", "admin")
                .claim("displayName", "CorpMind Admin")
                .claim("domainId", 1L)
                .claim("roles", List.of("SYSTEM_ADMIN"))
                .claim("tokenVersion", 1L)
                .id("jti-2")
                .issuedAt(Date.from(Instant.parse("2026-05-18T04:00:00Z")))
                .expiration(Date.from(Instant.parse("2026-05-18T06:00:00Z")))
                .signWith(Keys.hmacShaKeyFor(properties.getJwt().getSecret().getBytes(StandardCharsets.UTF_8)))
                .compact();

        assertThrows(ClientException.class, () -> new JjwtAccessTokenCodec(properties).parse(token));
    }

    private AuthServiceProperties properties() {
        AuthServiceProperties properties = new AuthServiceProperties();
        properties.getJwt().setIssuer("corpmind-service-auth");
        properties.getJwt().setSecret("replace-with-at-least-32-byte-jwt-secret");
        return properties;
    }
}

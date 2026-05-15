package org.nageoffer.corpmind.gateway.service.impl;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.nageoffer.corpmind.gateway.config.GatewayAuthProperties;
import org.nageoffer.corpmind.gateway.model.GatewayUserPrincipal;
import org.nageoffer.corpmind.gateway.model.RefreshTokenRecord;
import org.nageoffer.corpmind.gateway.service.RefreshTokenService;
import org.nageoffer.corpmind.gateway.support.Digests;
import org.nageoffer.corpmind.convention.exception.ClientException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * {@link RefreshTokenService} 的 Redis 实现：哈希存储刷新令牌元数据、Lua 预留防重放、家族吊销与 AT 黑名单。
 */
@Service
public class RedisRefreshTokenService implements RefreshTokenService {

    private final StringRedisTemplate stringRedisTemplate;

    private final DefaultRedisScript<Long> refreshTokenReserveScript;

    private final GatewayAuthProperties properties;

    /**
     * @param stringRedisTemplate        Redis 字符串操作模板
     * @param refreshTokenReserveScript 刷新令牌单次使用预留脚本（防并发重放）
     * @param properties               刷新令牌 TTL 等认证配置
     */
    public RedisRefreshTokenService(StringRedisTemplate stringRedisTemplate,
                                    DefaultRedisScript<Long> refreshTokenReserveScript,
                                    GatewayAuthProperties properties) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.refreshTokenReserveScript = refreshTokenReserveScript;
        this.properties = properties;
    }

    /** {@inheritDoc} */
    @Override
    public String issueRootToken(GatewayUserPrincipal principal, String clientId, String deviceHash) {
        // 1. 首次登录：新建令牌家族 ID
        String familyId = UUID.randomUUID().toString();
        // 2. 生成根 Refresh Token（无 parentTokenId）并写入 Redis
        return createAndStoreRefreshToken(principal, familyId, null, clientId, deviceHash);
    }

    /** {@inheritDoc} */
    @Override
    public RefreshTokenRecord findByRefreshToken(String refreshToken) {
        // 1. 解析明文 RT 为 tokenId + secret
        ParsedRefreshToken parsed = parseRefreshToken(refreshToken);
        // 2. 按 tokenId 加载 Redis Hash 元数据
        RefreshTokenRecord current = load(parsed.tokenId());
        if (current == null) {
            throw new ClientException("refresh token not found");
        }
        // 3. 比对 SHA-256(完整 RT) 与存储摘要，防止仅泄露 tokenId 的攻击
        if (!Digests.sha256Hex(refreshToken).equals(current.tokenHash())) {
            throw new ClientException("refresh token digest mismatch");
        }
        return current;
    }

    /** {@inheritDoc} */
    @Override
    public String rotateToken(String refreshToken, String clientId, String deviceHash, GatewayUserPrincipal principal) {
        ParsedRefreshToken parsed = parseRefreshToken(refreshToken);
        RefreshTokenRecord current = findByRefreshToken(refreshToken);

        // 1. clientId / deviceHash 与签发时不一致 → 视为盗用，整族吊销
        if (!Objects.equals(current.clientId(), clientId) || !Objects.equals(current.deviceHash(), deviceHash)) {
            revokeFamily(current.familyId(), "device-mismatch");
            throw new ClientException("refresh token fingerprint mismatch");
        }
        // 2. 家族已被标记吊销则拒绝
        if (isFamilyRevoked(current.familyId())) {
            throw new ClientException("refresh token family revoked");
        }

        // ==================== Lua 单次使用预留（防并发双刷）====================
        // 3. 执行脚本：active→using 成功；已 using→0；已 used/revoked→2（重放）
        Long reserved = stringRedisTemplate.execute(
                refreshTokenReserveScript,
                List.of(refreshTokenKey(parsed.tokenId())),
                Instant.now().toString()
        );
        if (reserved == null || reserved == -1L) {
            throw new ClientException("refresh token expired");
        }
        if (reserved == 2L) {
            revokeFamily(current.familyId(), "replay-detected");
            throw new ClientException("refresh token replay detected");
        }
        if (reserved == 0L) {
            throw new ClientException("refresh token is already in use");
        }

        try {
            // 4. 同家族下签发子 RT，并将当前 RT 标记为 used
            String next = createAndStoreRefreshToken(principal, current.familyId(), current.tokenId(), clientId, deviceHash);
            stringRedisTemplate.opsForHash().put(refreshTokenKey(current.tokenId()), "status", "used");
            stringRedisTemplate.opsForHash().put(refreshTokenKey(current.tokenId()), "updated_at", Instant.now().toString());
            return next;
        } catch (RuntimeException exception) {
            revokeFamily(current.familyId(), "rotation-failed");
            throw exception;
        }
    }

    /** {@inheritDoc} */
    @Override
    public void revokeFamilyByRefreshToken(String refreshToken, String reason) {
        ParsedRefreshToken parsed = parseRefreshToken(refreshToken);
        RefreshTokenRecord current = load(parsed.tokenId());
        if (current != null) {
            revokeFamily(current.familyId(), reason);
        }
    }

    /** {@inheritDoc} */
    @Override
    public void blacklistAccessToken(String jti, long ttlSeconds) {
        if (!StringUtils.hasText(jti) || ttlSeconds <= 0) {
            return;
        }
        stringRedisTemplate.opsForValue().set(accessBlacklistKey(jti), "revoked", ttlSeconds, TimeUnit.SECONDS);
    }

    /** {@inheritDoc} */
    @Override
    public boolean isBlacklisted(String jti) {
        return StringUtils.hasText(jti) && Boolean.TRUE.equals(stringRedisTemplate.hasKey(accessBlacklistKey(jti)));
    }

    /**
     * 生成随机秘密、写入 Redis Hash/Set，并返回拼接后的明文刷新令牌。
     *
     * @param principal      用户主体
     * @param familyId       令牌家族 id
     * @param parentTokenId  父令牌 id；根令牌时为 {@code null}
     * @param clientId       客户端标识
     * @param deviceHash     设备指纹
     * @return 明文刷新令牌
     */
    private String createAndStoreRefreshToken(GatewayUserPrincipal principal,
                                              String familyId,
                                              String parentTokenId,
                                              String clientId,
                                              String deviceHash) {
        // 1. tokenId：Redis 主键，明文 RT 前半段
        String tokenId = UUID.randomUUID().toString();
        // 2. secret：明文 RT 后半段，仅存 SHA-256(完整 RT)
        String secret = UUID.randomUUID().toString().replace("-", "") + UUID.randomUUID().toString().replace("-", "");
        String refreshToken = tokenId + "." + secret;
        Instant expiresAt = Instant.now().plus(properties.getRefreshToken().getTtl());
        RefreshTokenRecord record = RefreshTokenRecord.builder()
                .tokenId(tokenId)
                .familyId(familyId)
                .parentTokenId(parentTokenId)
                .userId(principal.userId())
                .clientId(clientId)
                .deviceHash(deviceHash)
                .tokenHash(Digests.sha256Hex(refreshToken))
                .tokenVersion(principal.tokenVersion())
                .accessJti(principal.jti())
                .accessExpiresAt(Instant.now().plus(properties.getJwt().getAccessTokenTtl()))
                .status("active")
                .expiresAt(expiresAt)
                .build();
        Map<String, String> values = Map.ofEntries(
                Map.entry("token_id", record.tokenId()),
                Map.entry("family_id", record.familyId()),
                Map.entry("parent_token_id", record.parentTokenId() == null ? "" : record.parentTokenId()),
                Map.entry("user_id", record.userId()),
                Map.entry("client_id", record.clientId()),
                Map.entry("device_hash", record.deviceHash()),
                Map.entry("token_hash", record.tokenHash()),
                Map.entry("token_version", Long.toString(record.tokenVersion())),
                Map.entry("access_jti", record.accessJti() == null ? "" : record.accessJti()),
                Map.entry("access_expires_at", record.accessExpiresAt().toString()),
                Map.entry("status", record.status()),
                Map.entry("expires_at", record.expiresAt().toString()),
                Map.entry("updated_at", Instant.now().toString())
        );
        Duration ttl = properties.getRefreshToken().getTtl();
        stringRedisTemplate.opsForHash().putAll(refreshTokenKey(tokenId), values);
        stringRedisTemplate.expire(refreshTokenKey(tokenId), ttl);
        stringRedisTemplate.opsForSet().add(refreshFamilyKey(familyId), tokenId);
        stringRedisTemplate.expire(refreshFamilyKey(familyId), ttl);
        return refreshToken;
    }

    /**
     * @param tokenId Redis 中刷新令牌条目的主键
     * @return 记录；不存在或哈希为空时返回 {@code null}
     */
    private RefreshTokenRecord load(String tokenId) {
        Map<Object, Object> map = stringRedisTemplate.opsForHash().entries(refreshTokenKey(tokenId));
        if (map == null || map.isEmpty()) {
            return null;
        }
        return RefreshTokenRecord.builder()
                .tokenId(asString(map.get("token_id")))
                .familyId(asString(map.get("family_id")))
                .parentTokenId(asString(map.get("parent_token_id")))
                .userId(asString(map.get("user_id")))
                .clientId(asString(map.get("client_id")))
                .deviceHash(asString(map.get("device_hash")))
                .tokenHash(asString(map.get("token_hash")))
                .tokenVersion(Long.parseLong(asString(map.get("token_version"))))
                .accessJti(asString(map.get("access_jti")))
                .accessExpiresAt(parseInstant(asString(map.get("access_expires_at"))))
                .status(asString(map.get("status")))
                .expiresAt(Instant.parse(asString(map.get("expires_at"))))
                .build();
    }

    /**
     * 标记家族吊销并将成员令牌状态置为 revoked，对其仍有效的 AT jti 写入黑名单。
     *
     * @param familyId 令牌家族 id
     * @param reason   吊销原因
     */
    private void revokeFamily(String familyId, String reason) {
        // 1. 标记整族已吊销（阻止后续 rotate）
        stringRedisTemplate.opsForValue().set(refreshFamilyRevokedKey(familyId), reason,
                properties.getRefreshToken().getTtl());
        // 2. 遍历家族内所有 tokenId，置 revoked 并将仍有效的 AT jti 拉黑
        Set<String> tokenIds = stringRedisTemplate.opsForSet().members(refreshFamilyKey(familyId));
        if (tokenIds != null) {
            Instant now = Instant.now();
            for (String tokenId : tokenIds) {
                RefreshTokenRecord record = load(tokenId);
                stringRedisTemplate.opsForHash().put(refreshTokenKey(tokenId), "status", "revoked");
                stringRedisTemplate.opsForHash().put(refreshTokenKey(tokenId), "updated_at", now.toString());
                if (record != null && StringUtils.hasText(record.accessJti()) && record.accessExpiresAt() != null) {
                    long ttlSeconds = Duration.between(now, record.accessExpiresAt()).toSeconds();
                    blacklistAccessToken(record.accessJti(), ttlSeconds);
                }
            }
        }
    }

    /**
     * @param familyId 家族 id
     * @return 是否已被标记整族吊销
     */
    private boolean isFamilyRevoked(String familyId) {
        return Boolean.TRUE.equals(stringRedisTemplate.hasKey(refreshFamilyRevokedKey(familyId)));
    }

    /**
     * @param token 明文刷新令牌，格式须为 {@code tokenId.secret}
     * @return 解析出的 id 与秘密部分
     */
    private ParsedRefreshToken parseRefreshToken(String token) {
        if (!StringUtils.hasText(token) || !token.contains(".")) {
            throw new ClientException("malformed refresh token");
        }
        String[] parts = token.split("\\.", 2);
        if (parts.length != 2 || !StringUtils.hasText(parts[0]) || !StringUtils.hasText(parts[1])) {
            throw new ClientException("malformed refresh token");
        }
        return new ParsedRefreshToken(parts[0], parts[1]);
    }

    /**
     * @param tokenId 刷新令牌 id
     * @return Redis Hash 键
     */
    private String refreshTokenKey(String tokenId) {
        return "auth:refresh:" + tokenId;
    }

    /**
     * @param familyId 家族 id
     * @return 家族成员 tokenId 集合的 Redis 键
     */
    private String refreshFamilyKey(String familyId) {
        return "auth:refresh-family:" + familyId;
    }

    /**
     * @param familyId 家族 id
     * @return 家族吊销标记键
     */
    private String refreshFamilyRevokedKey(String familyId) {
        return "auth:refresh-family-revoked:" + familyId;
    }

    /**
     * @param jti 访问令牌 jti
     * @return 访问令牌黑名单键
     */
    private String accessBlacklistKey(String jti) {
        return "auth:blacklist:access:" + jti;
    }

    /**
     * @param value Redis 哈希字段原始值
     * @return 字符串形式，{@code null} 入参返回 {@code null}
     */
    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    /**
     * @param value ISO-8601 时间字符串
     * @return 解析后的时间；空串返回 {@code null}
     */
    private Instant parseInstant(String value) {
        return StringUtils.hasText(value) ? Instant.parse(value) : null;
    }

    /**
     * @param tokenId 刷新令牌 id 段
     * @param secret  刷新令牌秘密段
     */
    private record ParsedRefreshToken(String tokenId, String secret) {
    }
}

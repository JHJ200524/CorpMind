package org.nageoffer.corpmind.auth.infrastructure.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.nageoffer.corpmind.auth.domain.repository.TokenBlacklistRepository;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

/**
 * 基于 Redis TTL 的 access token jti 黑名单。
 */
@Repository
public class RedisTokenBlacklistRepository implements TokenBlacklistRepository {

    private static final String KEY_PREFIX = "corpmind:auth:access-token:blacklist:";

    private final StringRedisTemplate stringRedisTemplate;
    private final Clock clock;

    public RedisTokenBlacklistRepository(StringRedisTemplate stringRedisTemplate, Clock clock) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.clock = clock;
    }

    /**
     * <p><b>方法职责：</b>在令牌自然过期前禁止该 jti 再次使用。</p>
     * <p><b>执行链路：</b>计算剩余 TTL → {@code SET key 1 EX ttl}；已过期则跳过。</p>
     * <p><b>返回含义：</b>void。</p>
     */
    @Override
    public void blacklist(String jti, Instant expiresAt) {
        Duration ttl = Duration.between(clock.instant(), expiresAt);
        if (!ttl.isPositive()) {
            return;
        }
        stringRedisTemplate.opsForValue().set(KEY_PREFIX + jti, "1", ttl);
    }

    /**
     * <p><b>方法职责：</b>判断 jti 是否已登出黑名单。</p>
     * <p><b>返回含义：</b>{@code true} 表示应拒绝访问。</p>
     */
    @Override
    public boolean isBlacklisted(String jti) {
        return Boolean.TRUE.equals(stringRedisTemplate.hasKey(KEY_PREFIX + jti));
    }
}

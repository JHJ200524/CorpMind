package org.nageoffer.corpmind.gateway.ratelimit;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.nageoffer.corpmind.gateway.config.GatewayRateLimitProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;
import reactor.core.publisher.Mono;

/**
 * 基于 Spring Cloud Gateway {@link RedisRateLimiter} 的统一 QPS 检查服务。
 * <p>按 limiterId 缓存限流器实例，避免重复创建；Redis 异常时返回 unavailable 而非默认放行。
 * </p>
 */
@Component
public class GatewayRateLimitService {

    private static final Logger log = LoggerFactory.getLogger(GatewayRateLimitService.class);

    /** 供 RedisRateLimiter 初始化 Redis 连接等。 */
    private final ApplicationContext applicationContext;

    /** 读取 replenishRate / burstCapacity。 */
    private final GatewayRateLimitProperties properties;

    /** limiterId → 已配置的 RedisRateLimiter。 */
    private final Map<String, RedisRateLimiter> limiters = new ConcurrentHashMap<>();

    public GatewayRateLimitService(ApplicationContext applicationContext,
                                   GatewayRateLimitProperties properties) {
        this.applicationContext = applicationContext;
        this.properties = properties;
    }

    /**
     * 对指定策略与限流键执行一次令牌消耗检查。
     *
     * @param policy 路径匹配结果（含 limiterId）
     * @param key    KeyResolver 产出的键，如 ip:1.2.3.4
     * @return allowed / blocked / unavailable 三种结果
     */
    public Mono<RateLimitCheckResult> check(RateLimitPolicyMatcher.MatchedPolicy policy, String key) {
        Assert.notNull(policy, "policy must not be null");
        Assert.hasText(key, "key must not be blank");
        // 每个 limiterId 只构建一次 RedisRateLimiter
        RedisRateLimiter limiter = limiters.computeIfAbsent(policy.limiterId(), this::createLimiter);
        return limiter.isAllowed(policy.limiterId(), key)
                .map(response -> response.isAllowed()
                        ? RateLimitCheckResult.allowed(policy, response.getHeaders())
                        : RateLimitCheckResult.blocked(policy, response.getHeaders()))
                .onErrorResume(exception -> {
                    log.error("Gateway rate limit Redis check failed, policy={}, key={}", policy.policyCode(), key, exception);
                    return Mono.just(RateLimitCheckResult.unavailable(policy, exception));
                });
    }

    /**
     * 从配置 policies 表创建并初始化 RedisRateLimiter。
     */
    private RedisRateLimiter createLimiter(String limiterId) {
        GatewayRateLimitProperties.RateLimitPolicyProperties policy = properties.getPolicies().get(limiterId);
        if (policy == null) {
            throw new IllegalStateException("Missing rate limit policy config: " + limiterId);
        }
        RedisRateLimiter limiter = new RedisRateLimiter(policy.getReplenishRate(), policy.getBurstCapacity(), policy.getRequestedTokens());
        limiter.setApplicationContext(applicationContext);
        limiter.setIncludeHeaders(true);
        return limiter;
    }

    /**
     * QPS 检查结果，供 {@link GatewayRateLimitWebFilter} 分支处理。
     */
    public record RateLimitCheckResult(
            boolean allowed,
            boolean unavailable,
            RateLimitPolicyMatcher.MatchedPolicy policy,
            Map<String, String> headers,
            Throwable error
    ) {

        private static RateLimitCheckResult allowed(RateLimitPolicyMatcher.MatchedPolicy policy, Map<String, String> headers) {
            return new RateLimitCheckResult(true, false, policy, headers, null);
        }

        private static RateLimitCheckResult blocked(RateLimitPolicyMatcher.MatchedPolicy policy, Map<String, String> headers) {
            return new RateLimitCheckResult(false, false, policy, headers, null);
        }

        private static RateLimitCheckResult unavailable(RateLimitPolicyMatcher.MatchedPolicy policy, Throwable error) {
            return new RateLimitCheckResult(false, true, policy, Map.<String, String>of(), error);
        }
    }
}

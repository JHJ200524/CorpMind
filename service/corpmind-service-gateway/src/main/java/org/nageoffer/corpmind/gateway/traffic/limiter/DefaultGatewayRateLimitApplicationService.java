package org.nageoffer.corpmind.gateway.traffic.limiter;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.nageoffer.corpmind.gateway.traffic.config.GatewayRateLimitProperties;
import org.nageoffer.corpmind.gateway.traffic.support.ClientIpResolver;
import org.nageoffer.corpmind.gateway.traffic.support.RateLimitMetrics;
import org.nageoffer.corpmind.user.core.UserConstant;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * {@link GatewayRateLimitApplicationService} 默认实现：按路径匹配策略并委托 Redis 令牌桶。
 */
@Service
@RequiredArgsConstructor
public class DefaultGatewayRateLimitApplicationService implements GatewayRateLimitApplicationService {

    // Spring上下文，用于给Redis限流器注入依赖
    private final ApplicationContext applicationContext;
    // 限流配置类（开关、策略、重试时间等）
    private final GatewayRateLimitProperties properties;
    // 策略匹配器：根据请求路径匹配对应的限流规则
    private final RateLimitPolicyMatcher policyMatcher;
    // 客户端IP解析器
    private final ClientIpResolver clientIpResolver;
    // 限流指标监控（放行/拦截/异常计数）
    private final RateLimitMetrics metrics;
    // 本地缓存：限流器ID → RedisRateLimiter实例，避免重复创建
    private final Map<String, RedisRateLimiter> limiters = new ConcurrentHashMap<>();

    /**
     * <p><b>方法职责：</b>对单次 HTTP 交换执行 QPS 限流判定，输出是否放行及对外展示字段。</p>
     * <p><b>执行链路：</b></p>
     * <ol>
     *   <li>{@code enabled=false} → 直接 {@link RateLimitDecision#bypass()}</li>
     *   <li>{@link RateLimitPolicyMatcher#matchQpsPolicy} 无匹配 → bypass</li>
     *   <li>按策略获取/缓存 {@link RedisRateLimiter}，{@link #resolveKey} 生成维度键后 {@code isAllowed}</li>
     *   <li>允许则 {@link RateLimitMetrics#recordAllowed}；拒绝则 {@link RateLimitMetrics#recordBlocked}</li>
     * </ol>
     * <p><b>异常兜底：</b>Redis/限流器调用失败时 fail-closed：{@code unavailable=true}、{@code allowed=false}，
     * 记录 {@link RateLimitMetrics#recordUnavailable}，由 Web 过滤器写 503。</p>
     * <p><b>返回含义：</b>{@link RateLimitDecision} — {@code matched=false} 未命中策略；
     * {@code matched=true && allowed=true} 放行；{@code allowed=false} 触发 429 或 503（看 {@code unavailable}）。</p>
     */
    @Override
    public Mono<RateLimitDecision> check(ServerWebExchange exchange) {
        // 1. 全局开关关闭 → 直接放行
        if (!properties.isEnabled()) {
            return Mono.just(RateLimitDecision.bypass());
        }

        // 2. 匹配请求对应的限流策略 → 无策略直接放行
        return Mono.justOrEmpty(policyMatcher.matchQpsPolicy(exchange.getRequest()))
                .flatMap(policy -> {
                    // 3. 获取限流器 + 生成限流键（ip:xxx / user:xxx）+ 执行限流
                    return limiter(policy).isAllowed(
                                    policy.limiterId(),
                                    resolveKey(exchange, policy.dimension())
                            )
                            .map(result -> {
                                // 4.1 限流通过：记录指标 + 返回放行结果
                                if (result.isAllowed()) {
                                    metrics.recordAllowed(policy.policyCode());
                                    return new RateLimitDecision(
                                            true, true, false,
                                            policy.policyCode(), policy.dimension(),
                                            policy.limit(), properties.getRetryAfterSeconds().getQps(),
                                            null
                                    );
                                }
                                // 4.2 限流拦截：记录指标 + 返回拒绝结果（429）
                                metrics.recordBlocked(policy.policyCode());
                                return new RateLimitDecision(
                                        true, false, false,
                                        policy.policyCode(), policy.dimension(),
                                        policy.limit(), properties.getRetryAfterSeconds().getQps(),
                                        "请求过于频繁，请稍后重试"
                                );
                            })
                            // 5. 异常兜底：Redis挂了/限流器异常 → 拒绝请求（503）
                            .onErrorResume(error -> {
                                metrics.recordUnavailable(policy.policyCode());
                                return Mono.just(new RateLimitDecision(
                                        true, false, true,
                                        policy.policyCode(), policy.dimension(),
                                        policy.limit(), properties.getRetryAfterSeconds().getQps(),
                                        "Rate limit dependency unavailable"
                                ));
                            });
                })
                // 6. 未匹配到任何限流策略 → 直接放行
                .defaultIfEmpty(RateLimitDecision.bypass());
    }

    /**
     * <p><b>方法职责：</b>按 limiterId 懒加载并缓存 {@link RedisRateLimiter} 实例。</p>
     * <p><b>执行链路：</b>{@code ConcurrentHashMap.computeIfAbsent} → 读取 {@code policies[limiterId]} → 构造 limiter 并注入 ApplicationContext。</p>
     * <p><b>异常兜底：</b>配置缺失时在首次使用时由 {@link RateLimitPolicyMatcher} 已校验；此处不额外捕获。</p>
     * <p><b>返回含义：</b>可复用的限流器 Bean 代理。</p>
     */
    private RedisRateLimiter limiter(RateLimitPolicyMatcher.MatchedPolicy policy) {
        // 本地缓存：不存在则创建，存在直接返回
        return limiters.computeIfAbsent(policy.limiterId(), limiterId -> {
            // 1. 读取配置：令牌生成速率、桶容量、每次请求消耗令牌数
            GatewayRateLimitProperties.RateLimitPolicyProperties config =
                    properties.getPolicies().get(limiterId);

            // 2. 创建Spring官方Redis令牌桶限流器
            RedisRateLimiter limiter = new RedisRateLimiter(
                    config.getReplenishRate(),  // 每秒生成令牌数（控制QPS）
                    config.getBurstCapacity(),  // 桶最大容量（控制突发流量）
                    config.getRequestedTokens() // 每个请求消耗1个令牌
            );

            // 3. 注入Spring上下文（获取RedisTemplate依赖）
            limiter.setApplicationContext(applicationContext);
            // 4. 开启响应头返回限流信息（X-RateLimit-*）
            limiter.setIncludeHeaders(true);

            return limiter;
        });
    }

    /**
     * <p><b>方法职责：</b>生成 Redis 令牌桶使用的逻辑键，保证同维度请求共享计数。</p>
     * <p><b>执行链路：</b>维度为 {@code ip} → {@link ClientIpResolver}；维度为 user 时优先 {@code X-User-Id}，否则回退 IP。</p>
     * <p><b>异常兜底：</b>无。</p>
     * <p><b>返回含义：</b>{@code ip:...} 或 {@code user:...} 前缀键。</p>
     */
    private String resolveKey(ServerWebExchange exchange, String dimension) {
        if ("ip".equals(dimension)) {
            return "ip:" + clientIpResolver.resolve(exchange.getRequest());
        }
        String userId = exchange.getRequest().getHeaders().getFirst(UserConstant.HEADER_X_USER_ID);
        if (StringUtils.hasText(userId)) {
            return "user:" + userId;
        }
        return "ip:" + clientIpResolver.resolve(exchange.getRequest());
    }
}

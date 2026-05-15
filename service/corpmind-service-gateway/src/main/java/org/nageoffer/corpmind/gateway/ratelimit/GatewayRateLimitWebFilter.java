package org.nageoffer.corpmind.gateway.ratelimit;

import org.nageoffer.corpmind.gateway.config.GatewayRateLimitProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * 网关全局限流 WebFilter：对本地鉴权接口与代理路由做 QPS 令牌桶保护。
 * <p>
 * 执行顺序 {@link #getOrder()} = 0，早于聊天并发过滤器（10）。
 * 未匹配策略的请求直接 {@code chain.filter}。
 * </p>
 */
@Component
public class GatewayRateLimitWebFilter implements WebFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(GatewayRateLimitWebFilter.class);

    /** 限流总开关与 Retry-After 等。 */
    private final GatewayRateLimitProperties properties;

    /** 路径 → QPS 策略。 */
    private final RateLimitPolicyMatcher policyMatcher;

    /** Redis 令牌桶检查。 */
    private final GatewayRateLimitService rateLimitService;

    /** 匿名接口按 IP 限流。 */
    private final KeyResolver clientIpKeyResolver;

    /** 业务接口按用户或 IP 限流。 */
    private final KeyResolver userOrIpKeyResolver;

    /** 429/503 JSON 响应。 */
    private final RateLimitResponseWriter responseWriter;

    /** 允许/拒绝/Redis 错误指标。 */
    private final RateLimitMetrics metrics;

    public GatewayRateLimitWebFilter(GatewayRateLimitProperties properties,
                                     RateLimitPolicyMatcher policyMatcher,
                                     GatewayRateLimitService rateLimitService,
                                     @Qualifier("clientIpKeyResolver") KeyResolver clientIpKeyResolver,
                                     @Qualifier("userOrIpKeyResolver") KeyResolver userOrIpKeyResolver,
                                     RateLimitResponseWriter responseWriter,
                                     RateLimitMetrics metrics) {
        this.properties = properties;
        this.policyMatcher = policyMatcher;
        this.rateLimitService = rateLimitService;
        this.clientIpKeyResolver = clientIpKeyResolver;
        this.userOrIpKeyResolver = userOrIpKeyResolver;
        this.responseWriter = responseWriter;
        this.metrics = metrics;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        // 关闭限流时整链直通
        if (!properties.isEnabled()) {
            return chain.filter(exchange);
        }
        // 有匹配策略才进入限流分支，否则 switchIfEmpty 继续下游
        return Mono.justOrEmpty(policyMatcher.matchQpsPolicy(exchange.getRequest()))
                .flatMap(policy -> resolveKey(exchange, policy)
                        .flatMap(key -> rateLimitService.check(policy, key)
                                .flatMap(result -> {
                                    // 将 RedisRateLimiter 返回的 X-RateLimit-* 头透传给客户端
                                    result.headers().forEach((name, value) -> exchange.getResponse().getHeaders().add(name, value));
                                    if (result.unavailable()) {
                                        // Redis 不可用：503，避免误放行
                                        metrics.recordRedisError(policy.policyCode(), policy.routeTag(), policy.dimension(), "qps");
                                        log.error("Gateway QPS rate limit unavailable, path={}, policy={}, route={}, key={}",
                                                exchange.getRequest().getPath().value(), policy.policyCode(), policy.routeTag(), key, result.error());
                                        return responseWriter.writeServiceUnavailable(exchange, "Rate limit dependency unavailable, please retry later");
                                    }
                                    if (result.allowed()) {
                                        metrics.recordAllowed(policy.policyCode(), policy.routeTag(), policy.dimension(), "qps");
                                        return chain.filter(exchange);
                                    }
                                    // 令牌不足：429 + Retry-After
                                    metrics.recordBlocked(policy.policyCode(), policy.routeTag(), policy.dimension(), "qps");
                                    warnBlocked(exchange.getRequest(), policy, key, properties.getRetryAfterSeconds().getQps(), "qps");
                                    return responseWriter.writeTooManyRequests(exchange, policy.policyCode(), policy.dimension(),
                                            policy.limit(), properties.getRetryAfterSeconds().getQps());
                                })))
                .switchIfEmpty(chain.filter(exchange));
    }

    @Override
    public int getOrder() {
        return 0;
    }

    /**
     * 按策略维度选择 KeyResolver：ip 或 user（含未登录回落 IP）。
     */
    private Mono<String> resolveKey(ServerWebExchange exchange, RateLimitPolicyMatcher.MatchedPolicy policy) {
        if ("ip".equals(policy.dimension())) {
            return clientIpKeyResolver.resolve(exchange);
        }
        return userOrIpKeyResolver.resolve(exchange);
    }

    private void warnBlocked(ServerHttpRequest request,
                             RateLimitPolicyMatcher.MatchedPolicy policy,
                             String key,
                             int retryAfterSeconds,
                             String reason) {
        log.warn("Gateway rate limit blocked, path={}, policy={}, route={}, dimension={}, key={}, reason={}, retryAfterSeconds={}",
                request.getPath().value(), policy.policyCode(), policy.routeTag(), policy.dimension(), key, reason, retryAfterSeconds);
    }
}

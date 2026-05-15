package org.nageoffer.corpmind.gateway.ratelimit;

import org.nageoffer.corpmind.gateway.config.GatewayRateLimitProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * 模型生成类聊天接口的并发保护：Redis permit 贯穿整个请求生命周期。
 * <p>
 * 仅对 POST 且路径匹配流式/发送/completions 等端点生效；
 * 使用 {@link Mono#usingWhen} 在响应完成、取消或异常时释放 permit。
 * </p>
 */
@Component
public class ChatConcurrencyWebFilter implements WebFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(ChatConcurrencyWebFilter.class);

    private final GatewayRateLimitProperties properties;
    private final RateLimitPolicyMatcher policyMatcher;
    private final KeyResolver userOrIpKeyResolver;
    private final PermitIdGenerator permitIdGenerator;
    private final ChatConcurrencyRedisScriptExecutor chatConcurrencyRedisScriptExecutor;
    private final RateLimitResponseWriter responseWriter;
    private final RateLimitMetrics metrics;

    public ChatConcurrencyWebFilter(GatewayRateLimitProperties properties,
                                    RateLimitPolicyMatcher policyMatcher,
                                    @Qualifier("userOrIpKeyResolver") KeyResolver userOrIpKeyResolver,
                                    PermitIdGenerator permitIdGenerator,
                                    ChatConcurrencyRedisScriptExecutor chatConcurrencyRedisScriptExecutor,
                                    RateLimitResponseWriter responseWriter,
                                    RateLimitMetrics metrics) {
        this.properties = properties;
        this.policyMatcher = policyMatcher;
        this.userOrIpKeyResolver = userOrIpKeyResolver;
        this.permitIdGenerator = permitIdGenerator;
        this.chatConcurrencyRedisScriptExecutor = chatConcurrencyRedisScriptExecutor;
        this.responseWriter = responseWriter;
        this.metrics = metrics;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        // 未启用或非聊天并发路径则跳过
        if (!properties.isEnabled() || !policyMatcher.requiresChatConcurrency(exchange.getRequest())) {
            return chain.filter(exchange);
        }
        return userOrIpKeyResolver.resolve(exchange)
                .flatMap(subjectKey -> chatConcurrencyRedisScriptExecutor.acquire(
                                permitIdGenerator.generate(exchange.getRequest()),
                                subjectKey,
                                exchange.getRequest().getPath().value())
                        .flatMap(result -> {
                            if (!result.allowed()) {
                                // 根据 Lua reason 映射策略码与展示 limit
                                String policyCode = "global".equals(result.blockedDimension())
                                        ? RateLimitPolicyMatcher.POLICY_CHAT_CONCURRENCY_GLOBAL
                                        : RateLimitPolicyMatcher.POLICY_CHAT_CONCURRENCY_USER;
                                int limit = "global".equals(result.blockedDimension())
                                        ? properties.getConcurrency().getChat().getGlobal()
                                        : properties.getConcurrency().getChat().getPerUser();
                                String reason = "global".equals(result.blockedDimension()) ? "concurrency_global" : "concurrency_user";
                                metrics.recordBlocked(policyCode, exchange.getRequest().getPath().value(), result.blockedDimension(), reason);
                                log.warn("Gateway chat concurrency blocked, path={}, policy={}, dimension={}, subjectKey={}, userCurrent={}, globalCurrent={}, retryAfterSeconds={}",
                                        exchange.getRequest().getPath().value(), policyCode, result.blockedDimension(), subjectKey,
                                        result.userCurrent(), result.globalCurrent(), properties.getRetryAfterSeconds().getConcurrency());
                                return responseWriter.writeTooManyRequests(exchange, policyCode, result.blockedDimension(), limit,
                                        properties.getRetryAfterSeconds().getConcurrency());
                            }
                            metrics.recordAllowed(RateLimitPolicyMatcher.POLICY_CHAT_CONCURRENCY_USER,
                                    exchange.getRequest().getPath().value(), "user", "concurrency");
                            // 请求结束/取消/错误时均 release permit
                            return Mono.usingWhen(
                                    Mono.just(result.lease()),
                                    lease -> chain.filter(exchange),
                                    chatConcurrencyRedisScriptExecutor::release,
                                    (lease, error) -> chatConcurrencyRedisScriptExecutor.release(lease),
                                    chatConcurrencyRedisScriptExecutor::release
                            );
                        })
                        .onErrorResume(error -> {
                            metrics.recordRedisError(RateLimitPolicyMatcher.POLICY_CHAT_CONCURRENCY_USER,
                                    exchange.getRequest().getPath().value(), "user", "redis_error");
                            log.error("Gateway chat concurrency unavailable, path={}, subjectKey={}",
                                    exchange.getRequest().getPath().value(), subjectKey, error);
                            return responseWriter.writeServiceUnavailable(exchange, "Rate limit dependency unavailable, please retry later");
                        }));
    }

    @Override
    public int getOrder() {
        return 10;
    }
}

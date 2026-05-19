package org.nageoffer.corpmind.gateway.traffic.filter;

import lombok.RequiredArgsConstructor;
import org.nageoffer.corpmind.gateway.config.FilterOrders;
import org.nageoffer.corpmind.gateway.traffic.limiter.GatewayRateLimitApplicationService;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * QPS 限流 Web 过滤器（位于认证之后）。
 */
@Component
@RequiredArgsConstructor
public class GatewayRateLimitWebFilter implements WebFilter, Ordered {

    private final GatewayRateLimitApplicationService gatewayRateLimitApplicationService;
    private final RateLimitResponseWriter rateLimitResponseWriter;

    /**
     * <p><b>方法职责：</b>将应用层限流决策落实为继续转发或标准 JSON 拒绝响应。</p>
     * <p><b>执行链路：</b>{@link GatewayRateLimitApplicationService#check} → 未命中/允许 → {@code chain.filter}；拒绝 → {@link RateLimitResponseWriter}。</p>
     * <p><b>异常兜底：</b>check 内已将 Redis 失败转为 {@code unavailable}；本层不再二次捕获。</p>
     * <p><b>返回含义：</b>放行为下游链路的 {@code Mono<Void>}；拒绝为写毕 429/503 的 complete。</p>
     */
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        return gatewayRateLimitApplicationService.check(exchange).flatMap(decision -> {
            if (!decision.matched() || decision.allowed()) {
                return chain.filter(exchange);
            }
            if (decision.unavailable()) {
                return rateLimitResponseWriter.writeServiceUnavailable(exchange, decision.message());
            }
            return rateLimitResponseWriter.writeTooManyRequests(
                    exchange,
                    decision.policyCode(),
                    decision.dimension(),
                    decision.limit(),
                    decision.retryAfterSeconds()
            );
        });
    }

    @Override
    public int getOrder() {
        return FilterOrders.RATE_LIMIT;
    }
}

package org.nageoffer.corpmind.gateway.traffic.filter;

import lombok.RequiredArgsConstructor;
import org.nageoffer.corpmind.gateway.config.FilterOrders;
import org.nageoffer.corpmind.gateway.traffic.concurrency.ChatConcurrencyApplicationService;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * 对话并发 Web 过滤器（QPS 之后）。
 */
@Component
@RequiredArgsConstructor
public class ChatConcurrencyWebFilter implements WebFilter, Ordered {

    private final ChatConcurrencyApplicationService chatConcurrencyApplicationService;
    private final RateLimitResponseWriter rateLimitResponseWriter;

    /**
     * <p><b>方法职责：</b>对受保护对话请求占用/释放并发 permit，并在拒绝时返回统一限流响应。</p>
     * <p><b>执行链路：</b>{@link ChatConcurrencyApplicationService#acquire} → 无保护或未占用 → 直接 filter；
     * 有 lease → {@code Mono.usingWhen} 执行业务链并在完成/异常/取消时 {@link ChatConcurrencyApplicationService#release}。</p>
     * <p><b>异常兜底：</b>acquire 返回 {@code unavailable} 写 503；业务链异常仍走 release 回调。</p>
     * <p><b>返回含义：</b>与 {@link GatewayRateLimitWebFilter} 相同，{@code Mono<Void>} 表示本过滤器阶段结束。</p>
     */
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        return chatConcurrencyApplicationService.acquire(exchange).flatMap(result -> {
            if (!result.protectedRequest() || result.allowed()) {
                if (result.lease() == null) {
                    return chain.filter(exchange);
                }
                return Mono.usingWhen(
                        Mono.just(result.lease()),
                        lease -> chain.filter(exchange),
                        chatConcurrencyApplicationService::release,
                        (lease, error) -> chatConcurrencyApplicationService.release(lease),
                        chatConcurrencyApplicationService::release
                );
            }
            if (result.unavailable()) {
                return rateLimitResponseWriter.writeServiceUnavailable(exchange, result.message());
            }
            return rateLimitResponseWriter.writeTooManyRequests(
                    exchange,
                    result.policyCode(),
                    result.dimension(),
                    result.limit(),
                    result.retryAfterSeconds()
            );
        });
    }

    @Override
    public int getOrder() {
        return FilterOrders.CONCURRENCY;
    }
}

package org.nageoffer.corpmind.observability.filter;

import java.util.UUID;
import org.nageoffer.corpmind.observability.RequestMetadataHolder;
import org.nageoffer.corpmind.observability.RequestMetadataSnapshot;
import org.nageoffer.corpmind.observability.TraceConstants;
import org.nageoffer.corpmind.user.core.UserConstant;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * WebFlux 过滤器：与 {@link ServletRequestMetadataFilter} 等价的元数据与 MDC 绑定。
 */
public class ReactiveRequestMetadataWebFilter implements WebFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String requestId = headerOrDefault(request.getHeaders().getFirst(TraceConstants.HEADER_X_REQUEST_ID), UUID.randomUUID().toString());
        RequestMetadataSnapshot snapshot = new RequestMetadataSnapshot(
                requestId,
                request.getHeaders().getFirst(UserConstant.HEADER_X_DOMAIN_ID),
                request.getHeaders().getFirst(UserConstant.HEADER_X_USER_ID),
                request.getPath().value(),
                request.getPath().value()
        );
        exchange.getResponse().getHeaders().set(TraceConstants.HEADER_X_REQUEST_ID, requestId);
        bind(snapshot);
        return chain.filter(exchange).doFinally(signalType -> clear());
    }

    /** 尽早执行以便后续组件可读取 MDC。 */
    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }

    private void bind(RequestMetadataSnapshot snapshot) {
        RequestMetadataHolder.set(snapshot);
        MDC.put(TraceConstants.MDC_TRACE_ID, snapshot.requestId());
        putIfPresent(TraceConstants.MDC_DOMAIN_ID, snapshot.domainId());
        putIfPresent(TraceConstants.MDC_USER_ID, snapshot.userId());
        putIfPresent(TraceConstants.MDC_SERVICE, snapshot.service());
        putIfPresent(TraceConstants.MDC_ROUTE, snapshot.route());
    }

    private void clear() {
        RequestMetadataHolder.clear();
        MDC.remove(TraceConstants.MDC_TRACE_ID);
        MDC.remove(TraceConstants.MDC_DOMAIN_ID);
        MDC.remove(TraceConstants.MDC_USER_ID);
        MDC.remove(TraceConstants.MDC_SERVICE);
        MDC.remove(TraceConstants.MDC_ROUTE);
    }

    private void putIfPresent(String key, String value) {
        if (StringUtils.hasText(value)) {
            MDC.put(key, value);
        }
    }

    private String headerOrDefault(String value, String fallback) {
        return StringUtils.hasText(value) ? value : fallback;
    }
}

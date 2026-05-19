package org.nageoffer.corpmind.gateway.security.filter;

import java.util.List;
import org.nageoffer.corpmind.gateway.config.FilterOrders;
import org.nageoffer.corpmind.observability.TraceConstants;
import org.nageoffer.corpmind.user.core.UserConstant;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * 入站请求头清洗过滤器（最高优先级）。
 * <p>
 * 移除客户端可能伪造的内部透传头，防止绕过网关认证直接冒充用户身份访问下游。
 * </p>
 */
@Component
public class HeaderSanitizingFilter implements WebFilter, Ordered {

    /** 禁止由外部直接携带、仅允许网关注入的请求头名称。 */
    private static final List<String> INTERNAL_HEADERS = List.of(
            UserConstant.HEADER_X_USER_ID,
            UserConstant.HEADER_X_DOMAIN_ID,
            UserConstant.HEADER_X_DEPT_ID,
            UserConstant.HEADER_X_ROLE_CODES,
            UserConstant.HEADER_X_REQUEST_ID,
            TraceConstants.HEADER_X_REQUEST_ID
    );

    /**
     * <p><b>方法职责：</b>在整条过滤器链最前剥离不可信内部头，保证后续认证写入的头为唯一来源。</p>
     * <p><b>执行链路：</b>{@code request.mutate().headers(remove INTERNAL_HEADERS)} → {@code exchange.mutate(request)} → {@code chain.filter}。</p>
     * <p><b>异常兜底：</b>无业务分支；头操作失败由框架向上抛出。</p>
     * <p><b>返回含义：</b>下游过滤器收到的 exchange 已不含伪造透传头；{@code Mono<Void>} 为链式转发完成信号。</p>
     */
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest().mutate()
                .headers(headers -> INTERNAL_HEADERS.forEach(headers::remove))
                .build();
        return chain.filter(exchange.mutate().request(request).build());
    }

    @Override
    public int getOrder() {
        return FilterOrders.HEADER_SANITIZE;
    }
}

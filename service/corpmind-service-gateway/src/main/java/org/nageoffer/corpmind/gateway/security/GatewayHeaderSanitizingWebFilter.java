package org.nageoffer.corpmind.gateway.security;

import java.util.List;
import org.nageoffer.corpmind.gateway.core.UserConstant;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * 在过滤器链最前移除客户端伪造的内部用户头（用户 ID、域、部门、角色、请求 ID），
 * 避免外网绕过认证直接注入特权头；合法值仅由 {@link JwtAuthenticationWebFilter} 在认证通过后写入。
 */
@Component
public class GatewayHeaderSanitizingWebFilter implements WebFilter, Ordered {

    private static final List<String> INTERNAL_HEADERS = List.of(
            UserConstant.HEADER_X_USER_ID,
            UserConstant.HEADER_X_DOMAIN_ID,
            UserConstant.HEADER_X_DEPT_ID,
            UserConstant.HEADER_X_ROLE_CODES,
            UserConstant.HEADER_X_REQUEST_ID
    );

    /**
     * 从入站请求中剥离内部用户相关请求头后再交给后续过滤器。
     *
     * @param exchange 当前请求/响应交换
     * @param chain    后续过滤器链
     * @return 委托给 {@code chain} 的异步完成信号
     */
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        // 1. 剥离客户端可能伪造的内部用户头，防止绕过 JWT 直接冒充用户
        ServerHttpRequest sanitizedRequest = exchange.getRequest().mutate()
                .headers(headers -> INTERNAL_HEADERS.forEach(headers::remove))
                .build();
        // 2. 将净化后的请求交给后续过滤器（含 JwtAuthenticationWebFilter 重新写入合法头）
        return chain.filter(exchange.mutate().request(sanitizedRequest).build());
    }

    /**
     * @return 最高优先级，保证先于其他 {@link WebFilter} 清理入站头
     */
    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}

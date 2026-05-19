package org.nageoffer.corpmind.gateway.route.filter;

import java.net.URI;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.nageoffer.corpmind.gateway.route.resolver.GrayRouteResolver;
import org.nageoffer.corpmind.user.core.UserConstant;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.stereotype.Component;

/**
 * 灰度路由 Gateway 过滤器工厂。
 * <p>
 * 在认证过滤器注入用户/域头之后执行，将 {@link ServerWebExchangeUtils#GATEWAY_REQUEST_URL_ATTR}
 * 重写为灰度目标 URI。
 * </p>
 */
@Component
@RequiredArgsConstructor
public class GrayRouteGatewayFilter {

    private final GrayRouteResolver grayRouteResolver;

    /**
     * <p><b>方法职责：</b>为单条 Route 生成灰度过滤器，在转发前重写目标 URI。</p>
     * <p><b>执行链路：</b>读 domain/user 头与全量头 → {@link GrayRouteResolver#resolve} → 写入 {@link ServerWebExchangeUtils#GATEWAY_REQUEST_URL_ATTR} → {@code chain.filter}。</p>
     * <p><b>异常兜底：</b>灰度模块异常由 Gateway 全局异常处理；本 lambda 不吞错。</p>
     * <p><b>返回含义：</b>可注册的 {@link GatewayFilter} 实例；每次请求返回新的转发目标。</p>
     */
    public GatewayFilter apply(String routeKey, String defaultUri) {
        return (exchange, chain) -> {
            GrayRouteResolver.GrayRouteDecision decision = grayRouteResolver.resolve(
                    routeKey,
                    defaultUri,
                    exchange.getRequest().getHeaders().getFirst(UserConstant.HEADER_X_DOMAIN_ID),
                    exchange.getRequest().getHeaders().getFirst(UserConstant.HEADER_X_USER_ID),
                    Map.copyOf(exchange.getRequest().getHeaders().toSingleValueMap())
            );
            exchange.getAttributes().put(ServerWebExchangeUtils.GATEWAY_REQUEST_URL_ATTR, URI.create(decision.resolvedUri()));
            return chain.filter(exchange);
        };
    }
}

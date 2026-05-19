package org.nageoffer.corpmind.gateway.route.config;

import java.util.ArrayList;
import java.util.List;
import org.nageoffer.corpmind.gateway.route.filter.GrayRouteGatewayFilter;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.CollectionUtils;

/**
 * 编程式注册 Spring Cloud Gateway {@link RouteLocator}。
 * <p>
 * 支持通过 {@link GatewayRouteProperties} 完全自定义路由，或在缺省时注册 Auth / Chat-BFF / Ingestion 默认路由。
 * </p>
 */
@Configuration
public class GatewayRouteLocatorConfiguration {

    /**
     * <p><b>方法职责：</b>注册 Spring Cloud Gateway 路由表（含可选灰度过滤器）。</p>
     * <p><b>执行链路：</b>definitions 为空则 {@link #defaultDefinitions} → 逐条 {@code routes.route(id).path.filters.uri}。</p>
     * <p><b>异常兜底：</b>配置错误在启动期由 Gateway 校验；运行时 URI 非法由转发层报错。</p>
     * <p><b>返回含义：</b>{@link RouteLocator} Bean，供 Gateway 自动发现并发布路由。</p>
     */
    @Bean
    public RouteLocator gatewayRoutes(RouteLocatorBuilder builder,
                                      GatewayRouteProperties properties,
                                      GrayRouteGatewayFilter grayRouteGatewayFilter) {
        List<GatewayRouteProperties.RouteDefinition> definitions = CollectionUtils.isEmpty(properties.getDefinitions())
                ? defaultDefinitions(properties)
                : properties.getDefinitions();
        RouteLocatorBuilder.Builder routes = builder.routes();
        for (GatewayRouteProperties.RouteDefinition definition : definitions) {
            routes.route(definition.getId(), predicate -> predicate
                    .path(definition.getPaths().toArray(String[]::new))
                    .filters(filters -> definition.isGrayEnabled()
                            ? filters.filter(grayRouteGatewayFilter.apply(definition.getRouteKey(), definition.getUri()))
                            : filters)
                    .uri(definition.getUri()));
        }
        return routes.build();
    }

    /** 内置默认路由：认证无灰度，对话与 ingestion 启用灰度。 */
    private List<GatewayRouteProperties.RouteDefinition> defaultDefinitions(GatewayRouteProperties properties) {
        List<GatewayRouteProperties.RouteDefinition> definitions = new ArrayList<>();
        definitions.add(definition("auth-service", "auth", List.of("/api/v1/auth/**"), properties.getAuthUri(), false));
        definitions.add(definition("ingestion-orch-route", "ingestion-orch",
                List.of("/api/v1/ingestion/tasks", "/api/v1/ingestion/tasks/**", "/api/v1/knowledge-bases/*/documents/upload"),
                properties.getIngestionOrchUri(), true));
        definitions.add(definition("chat-bff-route", "chat-bff",
                List.of("/api/v1/chat", "/api/v1/chat/**", "/api/v1/conversations/**",
                        "/api/v1/knowledge-bases/**", "/api/v1/feedback/**", "/api/v1/audit-logs/**"),
                properties.getChatBffUri(), true));
        return definitions;
    }

    private GatewayRouteProperties.RouteDefinition definition(String id,
                                                              String routeKey,
                                                              List<String> paths,
                                                              String uri,
                                                              boolean grayEnabled) {
        GatewayRouteProperties.RouteDefinition definition = new GatewayRouteProperties.RouteDefinition();
        definition.setId(id);
        definition.setRouteKey(routeKey);
        definition.setPaths(paths);
        definition.setUri(uri);
        definition.setGrayEnabled(grayEnabled);
        return definition;
    }
}

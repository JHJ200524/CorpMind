package org.nageoffer.corpmind.gateway.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Spring Cloud Gateway 路由声明：按路径将流量转发至 Chat-BFF、文档入库编排等下游 URI。
 */
@Configuration
@EnableConfigurationProperties(GatewayRouteProperties.class)
public class GatewayRouteConfig {

    @Bean
    public RouteLocator gatewayRoutes(RouteLocatorBuilder builder, GatewayRouteProperties properties) {
        return builder.routes()
                .route("chat-bff", route -> route
                        .path("/api/chat/**", "/api/kb/**", "/api/kbs/**", "/api/sessions/**", "/api/feedback/**")
                        .uri(properties.getChatBffUri()))
                .route("ingestion-orch", route -> route
                        .path("/api/ingestion/**")
                        .uri(properties.getIngestionOrchUri()))
                .build();
    }
}

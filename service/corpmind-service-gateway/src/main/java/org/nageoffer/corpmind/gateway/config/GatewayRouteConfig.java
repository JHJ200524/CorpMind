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

    /**
     * 声明网关路由：根据请求路径将流量转发到 Chat-BFF、文档入库编排等下游服务。
     *
     * @param builder    路由构建器
     * @param properties 下游服务基址（可由配置中心或环境变量覆盖）
     * @return 组装完成的路由定位器
     */
    @Bean
    public RouteLocator gatewayRoutes(RouteLocatorBuilder builder, GatewayRouteProperties properties) {
        return builder.routes()
                // 对话、知识库、会话、反馈 → Chat-BFF（JWT 过滤器已透传用户头）
                .route("chat-bff", route -> route
                        .path("/api/chat/**", "/api/kb/**", "/api/kbs/**", "/api/sessions/**", "/api/feedback/**")
                        .uri(properties.getChatBffUri()))
                // 文档入库编排 → ingestion-orch
                .route("ingestion-orch", route -> route
                        .path("/api/ingestion/**")
                        .uri(properties.getIngestionOrchUri()))
                .build();
    }
}

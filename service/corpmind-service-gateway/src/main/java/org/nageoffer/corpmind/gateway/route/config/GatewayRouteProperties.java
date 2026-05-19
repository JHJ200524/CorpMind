package org.nageoffer.corpmind.gateway.route.config;

import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Spring Cloud Gateway 路由定义配置。
 * <p>
 * 绑定前缀 {@code corpmind.gateway.routes}；未配置 {@link #definitions} 时使用内置默认三路由。
 * </p>
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "corpmind.gateway.routes")
public class GatewayRouteProperties {

    /** Auth 服务负载均衡 URI。 */
    private String authUri = "lb://corpmind-service-auth";

    /** Chat-BFF 负载均衡 URI。 */
    private String chatBffUri = "lb://corpmind-service-chat-bff";

    /** Ingestion 编排服务负载均衡 URI。 */
    private String ingestionOrchUri = "lb://corpmind-service-ingestion-orch";

    /** 显式路由表；为空时由 {@link GatewayRouteLocatorConfiguration} 生成默认项。 */
    private List<RouteDefinition> definitions = new ArrayList<>();

    /**
     * 单条 Gateway 路由定义。
     */
    @Getter
    @Setter
    public static class RouteDefinition {

        /** Spring Cloud Gateway 路由 ID。 */
        private String id;

        /** 灰度决策使用的路由键（传入 Gray 模块）。 */
        private String routeKey;

        /** 路径谓词列表（Ant 或 Path 模式）。 */
        private List<String> paths = new ArrayList<>();

        /** 目标 URI，通常为 {@code lb://service-name}。 */
        private String uri;

        /** 是否启用灰度过滤器重写 {@code GATEWAY_REQUEST_URL_ATTR}。 */
        private boolean grayEnabled;
    }
}

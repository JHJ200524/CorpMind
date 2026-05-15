package org.nageoffer.corpmind.gateway.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 网关动态路由目标地址配置，前缀 {@code corpmind.gateway.routes}，可由 Nacos 或本地 YAML 覆盖。
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "corpmind.gateway.routes")
public class GatewayRouteProperties {

    private String chatBffUri = "http://localhost:8081";

    private String ingestionOrchUri = "http://localhost:8082";

    private String agentRuntimeUri = "http://localhost:8091";
}

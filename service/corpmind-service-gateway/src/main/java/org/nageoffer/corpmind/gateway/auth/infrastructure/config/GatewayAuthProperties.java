package org.nageoffer.corpmind.gateway.auth.infrastructure.config;

import lombok.Getter;
import lombok.Setter;
import org.nageoffer.corpmind.gateway.config.GatewayAuthGrpcProperties;
import org.nageoffer.corpmind.gateway.config.GatewaySecurityProperties;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 网关与认证服务协作的配置聚合根。
 * <p>
 * 绑定前缀 {@code corpmind.gateway.auth}，聚合 gRPC 发现与路由权限（与 security 配置可二选一）。
 * </p>
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "corpmind.gateway.auth")
public class GatewayAuthProperties {

    /** Auth gRPC 目标解析配置。 */
    private GatewayAuthGrpcProperties grpc = new GatewayAuthGrpcProperties();

    /**
     * 路由权限规则；当 {@code corpmind.gateway.security.route-permissions} 未配置时作为回退源。
     */
    private GatewaySecurityProperties.RoutePermissionsProperties routePermissions =
            new GatewaySecurityProperties.RoutePermissionsProperties();
}

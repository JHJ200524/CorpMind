package org.nageoffer.corpmind.gateway.config;

import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 网关安全相关配置，绑定前缀 {@code corpmind.gateway.security}。
 * <p>
 * 主要用于路由级 RBAC 规则及（可选）权限缓存失效通道配置。
 * </p>
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "corpmind.gateway.security")
public class GatewaySecurityProperties {

    /** 路由权限子配置。 */
    private RoutePermissionsProperties routePermissions = new RoutePermissionsProperties();

    /**
     * 路由权限规则集合与 Redis 失效通知通道。
     */
    @Getter
    @Setter
    public static class RoutePermissionsProperties {

        /** 权限规则变更时发布的 Redis 频道（供多实例缓存失效）。 */
        private String redisChannel = "security:route-permissions:invalidate";

        /** 按路径/方法/角色匹配的授权规则列表。 */
        private List<RoutePermissionRuleProperties> rules = new ArrayList<>();
    }

    /**
     * 单条路由权限规则（Ant 路径 + HTTP 方法 + 角色集合）。
     */
    @Getter
    @Setter
    public static class RoutePermissionRuleProperties {

        /** 规则唯一 ID，便于运维与审计。 */
        private String id;

        /** Ant 风格路径模式，如 {@code /api/v1/admin/**}。 */
        private String pathPattern;

        /** 适用的 HTTP 方法；空表示所有方法。 */
        private List<String> methods = new ArrayList<>();

        /**
         * 满足任一即可放行的角色编码；
         * 空列表表示匹配到路径即放行（不校验角色）。
         */
        private List<String> anyRole = new ArrayList<>();
    }
}

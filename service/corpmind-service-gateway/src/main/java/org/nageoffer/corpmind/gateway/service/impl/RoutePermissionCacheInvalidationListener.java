package org.nageoffer.corpmind.gateway.service.impl;

import org.nageoffer.corpmind.gateway.service.RouteAuthorizationService;

/**
 * 订阅 Redis 权限失效广播：收到消息后清空本节点 {@link RouteAuthorizationService} 缓存。
 */
public class RoutePermissionCacheInvalidationListener {

    private final RouteAuthorizationService routeAuthorizationService;

    /**
     * @param routeAuthorizationService 通常为 {@link CachingRouteAuthorizationService} 实例
     */
    public RoutePermissionCacheInvalidationListener(RouteAuthorizationService routeAuthorizationService) {
        this.routeAuthorizationService = routeAuthorizationService;
    }

    /**
     * Redis 监听器回调：消息体与 pattern 当前未区分，统一执行全量缓存失效。
     *
     * @param message 频道载荷（实现未解析具体格式）
     * @param pattern 订阅模式（可选，由容器注入）
     */
    @SuppressWarnings("unused")
    public void onMessage(String message, String pattern) {
        // 收到 Redis 广播后清空本机路由权限判定缓存，下次请求按最新配置重算
        routeAuthorizationService.evictAll();
    }
}

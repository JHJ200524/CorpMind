package org.nageoffer.corpmind.gateway.security.permission;

import java.util.List;

/**
 * 网关路由级授权领域端口。
 */
public interface RouteAuthorizationService {

    /**
     * <p><b>方法职责：</b>在令牌已校验前提下，判断当前用户角色能否访问目标 API。</p>
     * <p><b>执行链路：</b>由 {@link org.nageoffer.corpmind.gateway.security.filter.GatewayAuthenticationFilter} 在内省成功后调用。</p>
     * <p><b>异常兜底：</b>由实现类定义；默认实现不抛 checked 异常。</p>
     * <p><b>返回含义：</b>{@code true} 允许进入后续限流与路由；{@code false} 网关返回 403。</p>
     */
    boolean isAllowed(String requestPath, String method, List<String> roleCodes);

    /**
     * <p><b>方法职责：</b>失效实现侧缓存（可选）。</p>
     * <p><b>执行链路：</b>默认空实现；{@link ConfigBackedRouteAuthorizationService} 清空 Caffeine。</p>
     * <p><b>异常兜底：</b>无。</p>
     * <p><b>返回含义：</b>void。</p>
     */
    default void evictAll() {
    }
}

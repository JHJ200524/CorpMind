package org.nageoffer.corpmind.gateway.service;

import java.util.List;

/**
 * 基于路径与方法的路由级授权：根据用户角色判断当前请求是否允许通过网关。
 */
public interface RouteAuthorizationService {

    /**
     * 判断指定 HTTP 请求在持有给定角色时是否允许访问。
     *
     * @param requestPath 请求路径（如 {@code /api/v1/foo}），不含查询串
     * @param method        HTTP 方法名，通常为大写（如 {@code GET}）
     * @param roleCodes     当前用户持有的角色编码列表
     * @return {@code true} 表示允许；{@code false} 表示拒绝（网关可返回 403）
     */
    boolean isAllowed(String requestPath, String method, List<String> roleCodes);

    /**
     * 使路径权限缓存全部失效（例如权限规则变更后由监听器调用）。无方法入参。
     */
    void evictAll();
}

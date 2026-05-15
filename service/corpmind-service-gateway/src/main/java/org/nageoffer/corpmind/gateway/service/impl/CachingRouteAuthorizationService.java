package org.nageoffer.corpmind.gateway.service.impl;

import com.github.benmanes.caffeine.cache.Cache;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.nageoffer.corpmind.gateway.config.GatewayAuthProperties;
import org.nageoffer.corpmind.gateway.model.RoutePermissionRule;
import org.nageoffer.corpmind.gateway.service.RouteAuthorizationService;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.AntPathMatcher;

/**
 * {@link RouteAuthorizationService} 的 Caffeine 缓存实现：按配置规则匹配路径与方法，并结合角色判定。
 */
@Service
public class CachingRouteAuthorizationService implements RouteAuthorizationService {

    private static final String CACHE_NAME = "gatewayRoutePermissions";

    private final AntPathMatcher antPathMatcher = new AntPathMatcher();

    private final List<RoutePermissionRule> rules;

    private final Cache<String, Boolean> cache;

    private final StringRedisTemplate stringRedisTemplate;

    private final GatewayAuthProperties properties;

    /**
     * 从配置装载规则并绑定 Caffeine 原生缓存；{@code routePermissionCacheManager} 须已注册名为 {@code gatewayRoutePermissions} 的缓存。
     *
     * @param properties                 含路由权限规则与 Redis 广播频道
     * @param routePermissionCacheManager Spring 封装的 Caffeine 缓存管理器
     * @param stringRedisTemplate         用于发布缓存失效消息
     */
    @SuppressWarnings("unchecked")
    public CachingRouteAuthorizationService(GatewayAuthProperties properties,
                                            CaffeineCacheManager routePermissionCacheManager,
                                            StringRedisTemplate stringRedisTemplate) {
        this.properties = properties;
        this.stringRedisTemplate = stringRedisTemplate;
        this.rules = properties.getRoutePermissions().getRules().stream()
                .map(rule -> RoutePermissionRule.builder()
                        .id(rule.getId())
                        .pathPattern(rule.getPathPattern())
                        .methods(List.copyOf(rule.getMethods()))
                        .anyRole(List.copyOf(rule.getAnyRole()))
                        .build())
                .toList();
        this.cache = (Cache<String, Boolean>) routePermissionCacheManager.getCache(CACHE_NAME).getNativeCache();
    }

    /** {@inheritDoc} */
    @Override
    public boolean isAllowed(String requestPath, String method, List<String> roleCodes) {
        // 1. 以「方法+路径+角色列表」为键做本地 Caffeine 缓存，未命中再计算
        String key = method + ":" + requestPath + ":" + String.join(",", roleCodes);
        return cache.get(key, ignored -> computeAllowed(requestPath, method, roleCodes));
    }

    /** {@inheritDoc} */
    @Override
    public void evictAll() {
        cache.invalidateAll();
    }

    /**
     * 向配置的 Redis 频道发布失效消息，触发各网关节点本地缓存清空。
     */
    public void publishInvalidation() {
        stringRedisTemplate.convertAndSend(properties.getRoutePermissions().getRedisChannel(), "evict-all");
    }

    /**
     * 按顺序匹配第一条适用规则；规则未要求角色或用户角色命中 {@code anyRole} 之一则放行；无匹配规则时默认放行。
     *
     * @param requestPath 请求路径
     * @param method        HTTP 方法
     * @param roleCodes     当前用户角色编码
     * @return 是否允许访问
     */
    private boolean computeAllowed(String requestPath, String method, List<String> roleCodes) {
        // 按配置顺序匹配第一条适用规则
        for (RoutePermissionRule rule : rules) {
            // 1. Ant 风格路径匹配
            if (!antPathMatcher.match(rule.pathPattern(), requestPath)) {
                continue;
            }
            // 2. 若规则限定了 HTTP 方法，须与当前请求一致
            if (!rule.methods().isEmpty() && rule.methods().stream().noneMatch(configured -> configured.equalsIgnoreCase(method))) {
                continue;
            }
            // 3. 规则未配置角色要求 → 已认证即可访问
            if (rule.anyRole().isEmpty()) {
                return true;
            }
            // 4. 用户角色与 anyRole 有交集则放行，否则拒绝
            return roleCodes.stream().anyMatch(rule.anyRole()::contains);
        }
        // 5. 无任何规则命中 → 默认放行（仅依赖 JWT 已认证）
        return true;
    }
}

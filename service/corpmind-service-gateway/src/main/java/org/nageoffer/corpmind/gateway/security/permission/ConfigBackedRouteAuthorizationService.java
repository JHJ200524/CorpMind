package org.nageoffer.corpmind.gateway.security.permission;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.nageoffer.corpmind.gateway.auth.infrastructure.config.GatewayAuthProperties;
import org.nageoffer.corpmind.gateway.config.GatewaySecurityProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.CollectionUtils;

/**
 * 基于配置的路由权限 {@link RouteAuthorizationService} 实现。
 */
@Component
public class ConfigBackedRouteAuthorizationService implements RouteAuthorizationService {

    private final AntPathMatcher antPathMatcher = new AntPathMatcher();
    private final Cache<String, Boolean> cache = Caffeine.newBuilder().maximumSize(1024).build();
    private final List<RouteRule> rules;

    public ConfigBackedRouteAuthorizationService(GatewaySecurityProperties securityProperties,
                                                 GatewayAuthProperties authProperties) {
        List<GatewaySecurityProperties.RoutePermissionRuleProperties> configuredRules =
                !CollectionUtils.isEmpty(securityProperties.getRoutePermissions().getRules())
                        ? securityProperties.getRoutePermissions().getRules()
                        : authProperties.getRoutePermissions().getRules();
        this.rules = configuredRules.stream()
                .map(rule -> new RouteRule(
                        rule.getId(),
                        rule.getPathPattern(),
                        new ArrayList<>(rule.getMethods()),
                        new ArrayList<>(rule.getAnyRole())))
                .collect(Collectors.toList());
    }

    /**
     * <p><b>方法职责：</b>判定已认证用户是否允许访问给定 path + method。</p>
     * <p><b>执行链路：</b>拼 cacheKey → Caffeine get → miss 时 {@link #computeAllowed}。</p>
     * <p><b>异常兜底：</b>无；规则在构造期已物化，运行时仅内存匹配。</p>
     * <p><b>返回含义：</b>{@code true} 继续转发；{@code false} 网关应返回 403。</p>
     */
    @Override
    public boolean isAllowed(String requestPath, String method, List<String> roleCodes) {
        String cacheKey = method + ":" + requestPath + ":" + String.join(",", roleCodes);
        return cache.get(cacheKey, key -> computeAllowed(requestPath, method, roleCodes));
    }

    /**
     * <p><b>方法职责：</b>清空权限判定缓存（配置热更新或多实例同步后调用）。</p>
     * <p><b>执行链路：</b>{@code cache.invalidateAll()}。</p>
     * <p><b>异常兜底：</b>无。</p>
     * <p><b>返回含义：</b>void；下次 {@link #isAllowed} 重新计算。</p>
     */
    @Override
    public void evictAll() {
        cache.invalidateAll();
    }

    /**
     * <p><b>方法职责：</b>按规则表顺序做 Ant 匹配并计算放行结果。</p>
     * <p><b>执行链路：</b>遍历 rules → 路径匹配 → 方法集合匹配（可空=全部）→ anyRole 空则放行 / 否则角色交集。</p>
     * <p><b>异常兜底：</b>无。</p>
     * <p><b>返回含义：</b>命中规则时返回该规则结论；全程未命中则默认 {@code true}（开放）。</p>
     */
    private boolean computeAllowed(String requestPath, String method, List<String> roleCodes) {
        for (RouteRule rule : rules) {
            if (!antPathMatcher.match(rule.pathPattern(), requestPath)) {
                continue;
            }
            if (!rule.methods().isEmpty() && rule.methods().stream().noneMatch(candidate -> candidate.equalsIgnoreCase(method))) {
                continue;
            }
            if (rule.anyRole().isEmpty()) {
                return true;
            }
            return roleCodes.stream().anyMatch(rule.anyRole()::contains);
        }
        return true;
    }

    private record RouteRule(String id, String pathPattern, List<String> methods, List<String> anyRole) {
    }
}

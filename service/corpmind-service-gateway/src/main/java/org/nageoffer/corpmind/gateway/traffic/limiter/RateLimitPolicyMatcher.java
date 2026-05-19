package org.nageoffer.corpmind.gateway.traffic.limiter;

import java.util.List;
import java.util.Optional;
import org.nageoffer.corpmind.gateway.traffic.config.GatewayRateLimitProperties;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;

@Component
public class RateLimitPolicyMatcher {

    public static final String POLICY_AUTH_LOGIN_IP = "AUTH_LOGIN_IP";
    public static final String POLICY_AUTH_REFRESH_IP = "AUTH_REFRESH_IP";
    public static final String POLICY_AUTH_WECHAT_IP = "AUTH_WECHAT_IP";
    public static final String POLICY_CHAT_QPS = "CHAT_QPS";
    public static final String POLICY_CHAT_CONCURRENCY_USER = "CHAT_CONCURRENCY_USER";
    public static final String POLICY_CHAT_CONCURRENCY_GLOBAL = "CHAT_CONCURRENCY_GLOBAL";
    public static final String POLICY_CRUD_USER = "CRUD_USER";
    public static final String POLICY_INGESTION_ADMIN_USER = "INGESTION_ADMIN_USER";

    private static final String LIMITER_AUTH_LOGIN_IP = "auth-login-ip";
    private static final String LIMITER_AUTH_REFRESH_IP = "auth-refresh-ip";
    private static final String LIMITER_AUTH_WECHAT_IP = "auth-wechat-ip";
    private static final String LIMITER_CHAT_SUBMIT = "chat-submit";
    private static final String LIMITER_CRUD_USER = "crud-user";
    private static final String LIMITER_INGESTION_ADMIN_USER = "ingestion-admin-user";

    private static final List<String> CRUD_PATTERNS = List.of(
            "/api/v1/knowledge-bases/**",
            "/api/v1/conversations/**",
            "/api/v1/feedback/**",
            "/api/v1/audit-logs/**"
    );

    private static final List<String> INGESTION_PATTERNS = List.of(
            "/api/v1/ingestion/**",
            "/api/v1/knowledge-bases/*/documents/upload"
    );

    private static final List<String> CHAT_CONCURRENCY_PATTERNS = List.of(
            "/api/v1/chat",
            "/api/v1/chat/completions"
    );

    private final AntPathMatcher antPathMatcher = new AntPathMatcher();
    private final GatewayRateLimitProperties properties;

    public RateLimitPolicyMatcher(GatewayRateLimitProperties properties) {
        this.properties = properties;
    }

    public Optional<MatchedPolicy> matchQpsPolicy(ServerHttpRequest request) {
        String path = request.getPath().value();
        if (isExcluded(request)) {
            return Optional.empty();
        }
        if ("/api/v1/auth/login".equals(path)) {
            return Optional.of(policy(LIMITER_AUTH_LOGIN_IP, POLICY_AUTH_LOGIN_IP, "ip", path));
        }
        if ("/api/v1/auth/refresh".equals(path)) {
            return Optional.of(policy(LIMITER_AUTH_REFRESH_IP, POLICY_AUTH_REFRESH_IP, "ip", path));
        }
        if ("/api/v1/auth/oauth/wechat/authorize-url".equals(path)
                || "/api/v1/auth/oauth/wechat/callback".equals(path)) {
            return Optional.of(policy(LIMITER_AUTH_WECHAT_IP, POLICY_AUTH_WECHAT_IP, "ip", path));
        }
        if ("/api/v1/chat".equals(path) || antPathMatcher.match("/api/v1/chat/**", path)) {
            return Optional.of(policy(LIMITER_CHAT_SUBMIT, POLICY_CHAT_QPS, "user", "/api/v1/chat/**"));
        }
        if (matchesAny(INGESTION_PATTERNS, path)) {
            return Optional.of(policy(LIMITER_INGESTION_ADMIN_USER, POLICY_INGESTION_ADMIN_USER, "user", "/api/v1/ingestion/**"));
        }
        if (matchesAny(CRUD_PATTERNS, path)) {
            return Optional.of(policy(LIMITER_CRUD_USER, POLICY_CRUD_USER, "user", path));
        }
        return Optional.empty();
    }

    public boolean requiresChatConcurrency(ServerHttpRequest request) {
        if (isExcluded(request)) {
            return false;
        }
        return request.getMethod() == HttpMethod.POST
                && matchesAny(CHAT_CONCURRENCY_PATTERNS, request.getPath().value());
    }

    private boolean isExcluded(ServerHttpRequest request) {
        if (properties.getExclusions().isSkipOptions() && request.getMethod() == HttpMethod.OPTIONS) {
            return true;
        }
        return matchesAny(properties.getExclusions().getPathPatterns(), request.getPath().value());
    }

    private boolean matchesAny(List<String> patterns, String path) {
        return patterns.stream().anyMatch(pattern -> antPathMatcher.match(pattern, path));
    }

    private MatchedPolicy policy(String limiterId,
                                 String policyCode,
                                 String dimension,
                                 String routeTag) {
        GatewayRateLimitProperties.RateLimitPolicyProperties config = properties.getPolicies().get(limiterId);
        if (config == null) {
            throw new IllegalStateException("Missing rate limit policy config: " + limiterId);
        }
        return new MatchedPolicy(
                limiterId,
                policyCode,
                dimension,
                routeTag,
                config.getBurstCapacity()
        );
    }

    public record MatchedPolicy(
            String limiterId,
            String policyCode,
            String dimension,
            String routeTag,
            int limit
    ) {
    }
}

package org.nageoffer.corpmind.gateway.ratelimit;

import java.util.List;
import java.util.Optional;
import org.nageoffer.corpmind.gateway.config.GatewayRateLimitProperties;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;

/**
 * 将入站请求路径与方法映射到预定义 QPS 策略或聊天并发保护范围。
 * <p>策略码用于日志、指标与 429 响应体；limiterId 关联 {@link GatewayRateLimitProperties#getPolicies()}。
 * </p>
 */
@Component
public class RateLimitPolicyMatcher {

    /** 登录接口按 IP 限流时的对外策略码。 */
    public static final String POLICY_AUTH_LOGIN_IP = "AUTH_LOGIN_IP";
    /** 刷新 Token 按 IP。 */
    public static final String POLICY_AUTH_REFRESH_IP = "AUTH_REFRESH_IP";
    /** 微信 OAuth 相关按 IP。 */
    public static final String POLICY_AUTH_WECHAT_IP = "AUTH_WECHAT_IP";
    /** 聊天 API QPS（用户维度）。 */
    public static final String POLICY_CHAT_QPS = "CHAT_QPS";
    /** 聊天并发：单用户满。 */
    public static final String POLICY_CHAT_CONCURRENCY_USER = "CHAT_CONCURRENCY_USER";
    /** 聊天并发：全站满。 */
    public static final String POLICY_CHAT_CONCURRENCY_GLOBAL = "CHAT_CONCURRENCY_GLOBAL";
    /** KB/会话/反馈等 CRUD。 */
    public static final String POLICY_CRUD_USER = "CRUD_USER";
    /** 入库编排管理接口。 */
    public static final String POLICY_INGESTION_ADMIN_USER = "INGESTION_ADMIN_USER";

    private static final String LIMITER_AUTH_LOGIN_IP = "auth-login-ip";
    private static final String LIMITER_AUTH_REFRESH_IP = "auth-refresh-ip";
    private static final String LIMITER_AUTH_WECHAT_IP = "auth-wechat-ip";
    private static final String LIMITER_CHAT_SUBMIT = "chat-submit";
    private static final String LIMITER_CRUD_USER = "crud-user";
    private static final String LIMITER_INGESTION_ADMIN_USER = "ingestion-admin-user";

    /** 走 CRUD_USER 策略的路径模式。 */
    private static final List<String> CRUD_PATTERNS = List.of(
            "/api/kb/**",
            "/api/kbs/**",
            "/api/sessions/**",
            "/api/feedback/**"
    );

    /** 需要持有 Redis 并发 permit 的 POST 路径（流式对话等）。 */
    private static final List<String> CHAT_CONCURRENCY_PATTERNS = List.of(
            "/api/chat/stream",
            "/api/chat/send",
            "/api/chat/completions"
    );

    private final AntPathMatcher antPathMatcher = new AntPathMatcher();
    private final GatewayRateLimitProperties properties;

    public RateLimitPolicyMatcher(GatewayRateLimitProperties properties) {
        this.properties = properties;
    }

    /**
     * 若请求命中某条 QPS 规则，返回匹配策略；否则 empty（不限 QPS）。
     */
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
        if ("/api/v1/auth/oauth/wechat/authorize-url".equals(path) || "/api/v1/auth/oauth/wechat/callback".equals(path)) {
            return Optional.of(policy(LIMITER_AUTH_WECHAT_IP, POLICY_AUTH_WECHAT_IP, "ip", path));
        }
        if (antPathMatcher.match("/api/chat/**", path)) {
            return Optional.of(policy(LIMITER_CHAT_SUBMIT, POLICY_CHAT_QPS, "user", "/api/chat/**"));
        }
        if (matchesAny(CRUD_PATTERNS, path)) {
            return Optional.of(policy(LIMITER_CRUD_USER, POLICY_CRUD_USER, "user", matchedPattern(CRUD_PATTERNS, path)));
        }
        if (antPathMatcher.match("/api/ingestion/**", path)) {
            return Optional.of(policy(LIMITER_INGESTION_ADMIN_USER, POLICY_INGESTION_ADMIN_USER, "user", "/api/ingestion/**"));
        }
        return Optional.empty();
    }

    /**
     * 是否为需要申请聊天并发 permit 的请求（POST + 路径在白名单内）。
     */
    public boolean requiresChatConcurrency(ServerHttpRequest request) {
        if (isExcluded(request)) {
            return false;
        }
        return request.getMethod() == HttpMethod.POST && matchesAny(CHAT_CONCURRENCY_PATTERNS, request.getPath().value());
    }

    /** OPTIONS 或 exclusions.pathPatterns 命中则跳过所有限流逻辑。 */
    private boolean isExcluded(ServerHttpRequest request) {
        if (properties.getExclusions().isSkipOptions() && request.getMethod() == HttpMethod.OPTIONS) {
            return true;
        }
        return matchesAny(properties.getExclusions().getPathPatterns(), request.getPath().value());
    }

    private boolean matchesAny(List<String> patterns, String path) {
        return patterns.stream().anyMatch(pattern -> antPathMatcher.match(pattern, path));
    }

    /** 返回第一个匹配的模式字符串，用于 route 指标标签。 */
    private String matchedPattern(List<String> patterns, String path) {
        return patterns.stream().filter(pattern -> antPathMatcher.match(pattern, path)).findFirst().orElse(path);
    }

    private MatchedPolicy policy(String limiterId, String policyCode, String dimension, String routeTag) {
        GatewayRateLimitProperties.RateLimitPolicyProperties config = properties.getPolicies().get(limiterId);
        if (config == null) {
            throw new IllegalStateException("Missing rate limit policy config: " + limiterId);
        }
        return new MatchedPolicy(limiterId, policyCode, dimension, routeTag, config.getBurstCapacity());
    }

    /**
     * 一次 QPS 匹配结果。
     *
     * @param limiterId   配置表 key，传给 RedisRateLimiter
     * @param policyCode  对外展示与指标用
     * @param dimension   ip 或 user
     * @param routeTag    路由/模式标签
     * @param limit       通常取 burstCapacity 写入 429 body
     */
    public record MatchedPolicy(
            String limiterId,
            String policyCode,
            String dimension,
            String routeTag,
            int limit
    ) {
    }
}

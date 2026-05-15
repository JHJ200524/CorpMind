package org.nageoffer.corpmind.gateway.config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 网关限流与聊天并发保护配置。
 * <p>绑定前缀 {@code corpmind.gateway.rate-limit}，与鉴权、路由配置分离，便于独立调参。
 * </p>
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "corpmind.gateway.rate-limit")
public class GatewayRateLimitProperties {

    /** 总开关：为 false 时 QPS 与并发过滤器均直通。 */
    private boolean enabled = true;

    /**
     * 解析客户端 IP 时按序尝试的代理头（如 X-Forwarded-For）。
     * 仅应在可信反向代理之后启用，避免客户端伪造。
     */
    private List<String> trustedProxyHeaders = new ArrayList<>(List.of("X-Forwarded-For", "X-Real-IP"));

    /**
     * QPS 策略表：key 为 limiterId（如 auth-login-ip），value 为令牌桶参数。
     * 与 {@link org.nageoffer.corpmind.gateway.ratelimit.RateLimitPolicyMatcher} 中的 limiter 常量对应。
     */
    private Map<String, RateLimitPolicyProperties> policies = new LinkedHashMap<>();

    /** 聊天流式接口的 Redis 并发 permit 配置。 */
    private ConcurrencyProperties concurrency = new ConcurrencyProperties();

    /** 429 响应头 {@code Retry-After} 的秒数，按限流类型区分。 */
    private RetryAfterProperties retryAfterSeconds = new RetryAfterProperties();

    /** 不参与限流的路径与方法（如 OPTIONS、actuator）。 */
    private ExclusionProperties exclusions = new ExclusionProperties();

    /**
     * 单条 QPS 策略：对应 Spring Cloud Gateway {@link org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter}。
     */
    @Getter
    @Setter
    public static class RateLimitPolicyProperties {

        /** 每秒补充的令牌数（steady QPS）。 */
        private int replenishRate;

        /** 桶容量（允许的突发请求数上限）。 */
        private int burstCapacity;

        /** 每次请求消耗的令牌数，默认 1。 */
        private int requestedTokens = 1;
    }

    /** 并发 permit 全局 TTL 与聊天维度限额。 */
    @Getter
    @Setter
    public static class ConcurrencyProperties {

        /** permit 与用户/全局集合键的 Redis 过期时间，防止泄漏堆积。 */
        private Duration ttl = Duration.ofMinutes(15);

        /** 聊天生成类接口的 per-user / global 并发上限。 */
        private ChatConcurrencyProperties chat = new ChatConcurrencyProperties();
    }

    /** 聊天并发：单用户与全站同时进行的流式请求数上限。 */
    @Getter
    @Setter
    public static class ChatConcurrencyProperties {

        /** 同一 subjectKey（用户或 IP）最多持有的 permit 数。 */
        private int perUser = 3;

        /** 全网关聊天并发 permit 总数上限。 */
        private int global = 100;
    }

    /** 客户端重试建议间隔（秒）。 */
    @Getter
    @Setter
    public static class RetryAfterProperties {

        /** QPS 被限流时的 Retry-After。 */
        private int qps = 1;

        /** 并发被限流时的 Retry-After。 */
        private int concurrency = 3;
    }

    /** 白名单：跳过限流匹配的路径模式。 */
    @Getter
    @Setter
    public static class ExclusionProperties {

        /** 是否为 OPTIONS 预检请求跳过限流。 */
        private boolean skipOptions = true;

        /** Ant 风格路径，如 {@code /actuator/**}。 */
        private List<String> pathPatterns = new ArrayList<>(List.of("/actuator/**"));
    }
}

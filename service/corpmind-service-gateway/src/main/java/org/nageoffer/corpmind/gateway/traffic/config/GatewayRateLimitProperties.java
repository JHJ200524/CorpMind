package org.nageoffer.corpmind.gateway.traffic.config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 网关流量治理配置：QPS 令牌桶、对话并发、重试间隔与排除路径。
 * <p>
 * 绑定前缀 {@code corpmind.gateway.rate-limit}。
 * </p>
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "corpmind.gateway.rate-limit")
public class GatewayRateLimitProperties {

    /** 总开关；关闭时 QPS 与并发均旁路。 */
    private boolean enabled = true;

    /** 解析客户端 IP 时优先读取的代理头（顺序敏感）。 */
    private List<String> trustedProxyHeaders = new ArrayList<>(List.of("X-Forwarded-For", "X-Real-IP"));

    /**
     * 限流器 ID → 令牌桶参数；键名与 {@link org.nageoffer.corpmind.gateway.traffic.limiter.RateLimitPolicyMatcher} 内部常量对应。
     */
    private Map<String, RateLimitPolicyProperties> policies = new LinkedHashMap<>();

    /** 对话并发许可子配置。 */
    private ConcurrencyProperties concurrency = new ConcurrencyProperties();

    /** 429/503 响应 {@code Retry-After} 建议秒数。 */
    private RetryAfterProperties retryAfterSeconds = new RetryAfterProperties();

    /** 不参与限流的路径与方法。 */
    private ExclusionProperties exclusions = new ExclusionProperties();

    /** Redis 令牌桶 replenish / burst 配置。 */
    @Getter
    @Setter
    public static class RateLimitPolicyProperties {

        /** 每秒补充令牌数。 */
        private int replenishRate;

        /** 桶容量（突发上限）。 */
        private int burstCapacity;

        /** 单次请求消耗令牌数。 */
        private int requestedTokens = 1;
    }

    @Getter
    @Setter
    public static class ConcurrencyProperties {

        /** 并发 permit 与集合键 TTL。 */
        private Duration ttl = Duration.ofMinutes(15);

        /** 对话接口并发阈值。 */
        private ChatConcurrencyProperties chat = new ChatConcurrencyProperties();
    }

    @Getter
    @Setter
    public static class ChatConcurrencyProperties {

        /** 单用户（或 IP）最大并发对话请求数。 */
        private int perUser = 3;

        /** 集群全局最大并发对话请求数。 */
        private int global = 100;
    }

    @Getter
    @Setter
    public static class RetryAfterProperties {

        /** QPS 限流触发时的 Retry-After（秒）。 */
        private int qps = 1;

        /** 并发限流触发时的 Retry-After（秒）。 */
        private int concurrency = 3;
    }

    @Getter
    @Setter
    public static class ExclusionProperties {

        /** 是否跳过 HTTP OPTIONS。 */
        private boolean skipOptions = true;

        /** Ant 路径模式列表，如 {@code /actuator/**}。 */
        private List<String> pathPatterns = new ArrayList<>(List.of("/actuator/**"));
    }
}

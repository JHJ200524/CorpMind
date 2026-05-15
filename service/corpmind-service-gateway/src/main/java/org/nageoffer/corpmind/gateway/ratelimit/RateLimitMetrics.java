package org.nageoffer.corpmind.gateway.ratelimit;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tags;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Component;

/**
 * 网关限流与聊天并发保护的 Micrometer 指标。
 * <p>标签：policy、route、dimension、reason；另维护全站聊天并发 gauge。
 * </p>
 */
@Component
public class RateLimitMetrics {

    private final MeterRegistry meterRegistry;

    /** 供 gateway_chat_concurrency_current gauge 读取。 */
    private final AtomicInteger chatGlobalCurrent = new AtomicInteger();

    public RateLimitMetrics(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
        meterRegistry.gauge("gateway_chat_concurrency_current", chatGlobalCurrent);
    }

    /** QPS 或并发检查通过。 */
    public void recordAllowed(String policy, String route, String dimension, String reason) {
        counter("gateway_rate_limit_allowed_total", policy, route, dimension, reason).increment();
    }

    /** 被限流拒绝（429）。 */
    public void recordBlocked(String policy, String route, String dimension, String reason) {
        counter("gateway_rate_limit_blocked_total", policy, route, dimension, reason).increment();
    }

    /** Redis/Lua 调用失败导致 503。 */
    public void recordRedisError(String policy, String route, String dimension, String reason) {
        counter("gateway_rate_limit_redis_error_total", policy, route, dimension, reason).increment();
    }

    /**
     * permit 释放：released=true 计数 release_total，否则 empty_total（重复释放或键已过期）。
     */
    public void recordPermitRelease(boolean released) {
        meterRegistry.counter(released ? "gateway_chat_permit_release_total" : "gateway_chat_permit_release_empty_total").increment();
    }

    /** 由 Lua 返回的全局 SCARD 更新 gauge，负值钳制为 0。 */
    public void updateChatGlobalCurrent(int current) {
        chatGlobalCurrent.set(Math.max(current, 0));
    }

    private Counter counter(String name, String policy, String route, String dimension, String reason) {
        return meterRegistry.counter(name, Tags.of(
                "policy", policy,
                "route", route,
                "dimension", dimension,
                "reason", reason
        ));
    }
}

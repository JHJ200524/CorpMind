package org.nageoffer.corpmind.gateway.traffic.support;

import io.micrometer.core.instrument.MeterRegistry;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Component;

/**
 * 网关限流与对话并发 Micrometer 指标门面。
 */
@Component
public class RateLimitMetrics {

    private final MeterRegistry meterRegistry;
    private final AtomicInteger chatGlobalCurrent = new AtomicInteger();

    public RateLimitMetrics(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
        meterRegistry.gauge("gateway_chat_concurrency_current", chatGlobalCurrent);
    }

    /**
     * <p><b>方法职责：</b>记录限流放行次数（按 policy 标签）。</p>
     * <p><b>返回含义：</b>void。</p>
     */
    public void recordAllowed(String policy) {
        meterRegistry.counter("gateway_rate_limit_allowed_total", "policy", policy).increment();
    }

    /**
     * <p><b>方法职责：</b>记录限流拒绝次数。</p>
     * <p><b>返回含义：</b>void。</p>
     */
    public void recordBlocked(String policy) {
        meterRegistry.counter("gateway_rate_limit_blocked_total", "policy", policy).increment();
    }

    /**
     * <p><b>方法职责：</b>记录限流依赖不可用次数（fail-closed 路径）。</p>
     * <p><b>返回含义：</b>void。</p>
     */
    public void recordUnavailable(String policy) {
        meterRegistry.counter("gateway_rate_limit_unavailable_total", "policy", policy).increment();
    }

    /**
     * <p><b>方法职责：</b>刷新全局对话并发 gauge 瞬时值。</p>
     * <p><b>执行链路：</b>由 Redis 脚本返回的 globalCount 驱动。</p>
     * <p><b>返回含义：</b>void。</p>
     */
    public void updateChatGlobalCurrent(int current) {
        chatGlobalCurrent.set(Math.max(current, 0));
    }
}

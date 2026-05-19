package org.nageoffer.corpmind.observability;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tags;
import io.micrometer.core.instrument.Timer;
import java.util.concurrent.Callable;

/**
 * Micrometer 指标封装：自动附加 traceId、domainId、userId、route 标签。
 */
public class CorpmindMetrics {

    private final MeterRegistry meterRegistry;

    public CorpmindMetrics(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    /**
     * 计数器 +1。
     *
     * @param metricName 指标名
     * @param tags       额外 tag 键值对（成对出现）
     */
    public void increment(String metricName, String... tags) {
        meterRegistry.counter(metricName, enrich(tags)).increment();
    }

    /**
     * 计时执行 callable 并记录 Timer。
     */
    public <T> T record(String metricName, Callable<T> callable, String... tags) throws Exception {
        Timer.Sample sample = Timer.start(meterRegistry);
        try {
            return callable.call();
        } finally {
            sample.stop(meterRegistry.timer(metricName, enrich(tags)));
        }
    }

    private Iterable<io.micrometer.core.instrument.Tag> enrich(String... tags) {
        Tags baseTags = Tags.of(
                "service", defaultValue(CurrentRequestMetadata.route(), "unknown"),
                "traceId", defaultValue(CurrentRequestMetadata.requestId(), "unknown"),
                "domainId", defaultValue(CurrentRequestMetadata.domainId(), "unknown"),
                "userId", defaultValue(CurrentRequestMetadata.userId(), "unknown")
        );
        return baseTags.and(Tags.of(tags));
    }

    private String defaultValue(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}

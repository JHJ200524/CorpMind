package org.nageoffer.corpmind.ingestionorch.integration;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.nageoffer.corpmind.ingestionorch.config.IngestionOrchProperties;
import org.nageoffer.corpmind.ingestionorch.model.message.IngestionTaskMessage;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * 将入库任务消息写入 Redis Stream 的发布器（当前为日志占位，便于后续接入 XADD 与消费者组）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisStreamTaskPublisher {

    private final StringRedisTemplate stringRedisTemplate;

    private final IngestionOrchProperties properties;

    public void publish(IngestionTaskMessage message) {
        log.info("Prepared ingestion task {} for stream {}. Wire Redis Streams publishing here.",
                message.getTaskId(),
                properties.getStreamKey());
    }
}

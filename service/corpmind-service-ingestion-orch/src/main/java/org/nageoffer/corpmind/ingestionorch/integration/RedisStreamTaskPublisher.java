package org.nageoffer.corpmind.ingestionorch.integration;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.nageoffer.corpmind.ingestionorch.config.IngestionOrchProperties;
import org.nageoffer.corpmind.ingestionorch.model.message.IngestionTaskMessage;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * 入库任务消息发布器：目标为 Redis Stream。
 * <p>
 * 当前实现仅记录日志；生产环境应使用 {@link StringRedisTemplate#opsForStream()} 执行 XADD，
 * 并配置消费者组与 ACK。
 * </p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RedisStreamTaskPublisher {

    /** 预留：序列化消息字段并 XADD 到 Stream。 */
    private final StringRedisTemplate stringRedisTemplate;

    /** 读取 {@link IngestionOrchProperties#getStreamKey()} 等配置。 */
    private final IngestionOrchProperties properties;

    /**
     * 将编排任务发布到下游（桩：打日志）。
     *
     * @param message 含 taskId、kbId、objectKey 等的载荷
     */
    public void publish(IngestionTaskMessage message) {
        // TODO: Map message -> MapRecord 并 stringRedisTemplate.opsForStream().add(streamKey, body)
        // 当前未使用 stringRedisTemplate，避免启动期强依赖 Redis 可用性
        log.info("Prepared ingestion task {} for stream {}. Wire Redis Streams publishing here.",
                message.getTaskId(),
                properties.getStreamKey());
    }
}

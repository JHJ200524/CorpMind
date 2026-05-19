package org.nageoffer.corpmind.ingestionorch.infrastructure.stream;

import java.util.LinkedHashMap;
import java.util.Map;
import org.nageoffer.corpmind.ingestionorch.config.IngestionOrchProperties;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * 基于 Redis Stream 的 {@link IngestionTaskStreamPublisher} 实现：将消息字段扁平为 Hash 条目写入。
 */
@Component
public class RedisStreamIngestionTaskPublisher implements IngestionTaskStreamPublisher {

    private final StringRedisTemplate stringRedisTemplate;
    private final IngestionOrchProperties properties;

    public RedisStreamIngestionTaskPublisher(StringRedisTemplate stringRedisTemplate,
                                             IngestionOrchProperties properties) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.properties = properties;
    }

    /**
     * 向配置的 {@link IngestionOrchProperties#getStreamKey()} 追加一条记录。
     */
    @Override
    public void publish(IngestionTaskMessage message) {
        // XADD：消费者组需与业务约定相同的 stream key
        stringRedisTemplate.opsForStream().add(MapRecord.create(properties.getStreamKey(), toBody(message)));
    }

    /**
     * 将领域消息转为 Redis Stream Map 体；键使用 snake_case 与 Worker 解析约定对齐。
     *
     * @param message 领域消息
     * @return 字段名到字符串值的映射（供单测与实现复用）
     */
    Map<String, String> toBody(IngestionTaskMessage message) {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("task_id", String.valueOf(message.getTaskId()));
        body.put("domain_id", String.valueOf(message.getDomainId()));
        body.put("kb_id", String.valueOf(message.getKbId()));
        body.put("document_id", String.valueOf(message.getDocumentId()));
        body.put("source_name", message.getSourceName());
        body.put("object_key", message.getObjectKey());
        body.put("document_type", message.getDocumentType());
        body.put("trace_id", message.getTraceId());
        body.put("created_at", message.getCreatedAt().toString());
        return body;
    }
}

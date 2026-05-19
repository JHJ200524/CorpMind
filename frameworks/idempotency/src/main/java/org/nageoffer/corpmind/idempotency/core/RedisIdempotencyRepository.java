package org.nageoffer.corpmind.idempotency.core;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.nageoffer.corpmind.convention.result.Result;
import org.nageoffer.corpmind.idempotency.config.IdempotencyProperties;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * 基于 Redis 的幂等状态存储：SETNX 抢占、JSON 序列化 {@link StoredIdempotencyRecord}。
 */
@RequiredArgsConstructor
public class RedisIdempotencyRepository {

    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final IdempotencyProperties properties;

    /** 尝试以 PROCESSING 状态占位；返回 false 表示键已存在。 */
    public boolean markProcessing(String key, String requestId, long ttlSeconds) {
        return Boolean.TRUE.equals(stringRedisTemplate.opsForValue().setIfAbsent(redisKey(key),
                write(new StoredIdempotencyRecord(IdempotencyState.PROCESSING, null, requestId)),
                Duration.ofSeconds(ttlSeconds)));
    }

    /** 读取当前记录。 */
    public Optional<StoredIdempotencyRecord> get(String key) {
        String value = stringRedisTemplate.opsForValue().get(redisKey(key));
        if (value == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(value, StoredIdempotencyRecord.class));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("failed to deserialize idempotency record", exception);
        }
    }

    /** 标记成功并缓存响应 JSON。 */
    public void markSucceeded(String key, Result<?> result, long ttlSeconds) {
        writeRecord(key, new StoredIdempotencyRecord(IdempotencyState.SUCCEEDED, write(result), result.getRequestId()), ttlSeconds);
    }

    /** 标记失败，便于客户端区分与重试。 */
    public void markFailed(String key, String requestId, long ttlSeconds) {
        writeRecord(key, new StoredIdempotencyRecord(IdempotencyState.FAILED, null, requestId), ttlSeconds);
    }

    /** 将缓存的 JSON 还原为 {@link Result}。 */
    public Result<?> deserializeResult(String responseJson) {
        try {
            return objectMapper.readValue(responseJson, Result.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("failed to deserialize cached idempotent result", exception);
        }
    }

    private void writeRecord(String key, StoredIdempotencyRecord record, long ttlSeconds) {
        stringRedisTemplate.opsForValue().set(redisKey(key), write(record), Duration.ofSeconds(ttlSeconds));
    }

    /** 拼接配置前缀与逻辑键。 */
    private String redisKey(String key) {
        return properties.getKeyPrefix() + ":" + key;
    }

    /** JSON 序列化。 */
    private String write(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("failed to serialize idempotency payload", exception);
        }
    }
}

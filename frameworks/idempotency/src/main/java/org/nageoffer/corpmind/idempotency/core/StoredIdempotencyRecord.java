package org.nageoffer.corpmind.idempotency.core;

/**
 * Redis 中持久化的幂等记录快照。
 *
 * @param state         当前状态
 * @param responseJson  成功时缓存的 Result JSON，可为 null
 * @param requestId     关联请求 ID
 */
public record StoredIdempotencyRecord(
        IdempotencyState state,
        String responseJson,
        String requestId
) {
}

package org.nageoffer.corpmind.idempotency.core;

/**
 * 幂等键 Redis 命名空间前缀维度。
 */
public enum IdempotencyScope {

    /** 按单次请求 ID 隔离。 */
    REQUEST,

    /** 按用户 ID 隔离。 */
    USER,

    /** 按租户/域 ID 隔离。 */
    DOMAIN
}

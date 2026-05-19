package org.nageoffer.corpmind.idempotency.core;

/**
 * 幂等记录在 Redis 中的生命周期状态。
 */
public enum IdempotencyState {

    /** 正在执行业务方法。 */
    PROCESSING,

    /** 已成功，可缓存响应体。 */
    SUCCEEDED,

    /** 执行失败，允许客户端换键重试。 */
    FAILED
}

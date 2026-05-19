package org.nageoffer.corpmind.idempotency.core;

/**
 * 检测到重复幂等键且前次已成功时的处理策略。
 */
public enum IdempotencyConflictStrategy {

    /** 抛出客户端错误。 */
    RETURN_ERROR,

    /** 反序列化并返回上次成功的 {@link org.nageoffer.corpmind.convention.result.Result}。 */
    RETURN_CACHED
}

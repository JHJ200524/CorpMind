package org.nageoffer.corpmind.idempotency.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.nageoffer.corpmind.idempotency.core.IdempotencyConflictStrategy;
import org.nageoffer.corpmind.idempotency.core.IdempotencyScope;

/**
 * 声明方法级幂等：依赖请求头中的幂等键，在 Redis 中记录处理状态与可选缓存响应。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Idempotent {

    /** 幂等键 HTTP 头名称，默认 {@code Idempotency-Key}。 */
    String headerName() default "Idempotency-Key";

    /** 键作用域：按请求、用户或域拼接命名空间。 */
    IdempotencyScope scope() default IdempotencyScope.USER;

    /** Redis 记录 TTL（秒）。 */
    long ttlSeconds() default 300;

    /** 重复请求且已成功时的策略：报错或返回缓存的 {@link org.nageoffer.corpmind.convention.result.Result}。 */
    IdempotencyConflictStrategy conflictStrategy() default IdempotencyConflictStrategy.RETURN_CACHED;
}

package org.nageoffer.corpmind.idempotency.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 幂等组件配置，前缀 {@code corpmind.idempotency}。
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "corpmind.idempotency")
public class IdempotencyProperties {

    /** Redis 键前缀，默认 {@code corpmind:idempotency}。 */
    private String keyPrefix = "corpmind:idempotency";
}

package org.nageoffer.corpmind.idempotency.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.nageoffer.corpmind.idempotency.core.RedisIdempotencyRepository;
import org.nageoffer.corpmind.idempotency.support.IdempotencyAspect;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * 幂等组件自动装配：Redis 仓库与 AOP 切面。
 */
@AutoConfiguration
@EnableConfigurationProperties(IdempotencyProperties.class)
public class IdempotencyAutoConfiguration {

    /** 默认 Redis 幂等仓库。 */
    @Bean
    @ConditionalOnMissingBean
    public RedisIdempotencyRepository redisIdempotencyRepository(StringRedisTemplate stringRedisTemplate,
                                                                 ObjectMapper objectMapper,
                                                                 IdempotencyProperties properties) {
        return new RedisIdempotencyRepository(stringRedisTemplate, objectMapper, properties);
    }

    /** 注册 {@link Idempotent} 切面。 */
    @Bean
    @ConditionalOnMissingBean
    public IdempotencyAspect idempotencyAspect(RedisIdempotencyRepository repository) {
        return new IdempotencyAspect(repository);
    }
}

package org.nageoffer.corpmind.outbox.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.nageoffer.corpmind.outbox.core.OutboxEventPublisher;
import org.nageoffer.corpmind.outbox.mapper.CorpmindOutboxMapper;
import org.nageoffer.corpmind.outbox.support.MybatisOutboxEventPublisher;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/**
 * 出站事件组件自动装配。
 */
@AutoConfiguration
public class OutboxAutoConfiguration {

    /** 存在 {@link CorpmindOutboxMapper} 时注册 MyBatis 发布器。 */
    @Bean
    @ConditionalOnMissingBean
    public OutboxEventPublisher outboxEventPublisher(CorpmindOutboxMapper mapper, ObjectMapper objectMapper) {
        return new MybatisOutboxEventPublisher(mapper, objectMapper);
    }
}

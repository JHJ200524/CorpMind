package org.nageoffer.corpmind.data.config;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/**
 * 数据访问自动装配：注册 MyBatis-Plus 域与时间戳填充处理器。
 */
@AutoConfiguration
@ConditionalOnClass(MetaObjectHandler.class)
public class DataAutoConfiguration {

    /** 默认元数据填充：domainId、createdAt、updatedAt。 */
    @Bean
    @ConditionalOnMissingBean
    public MetaObjectHandler corpmindMetaObjectHandler() {
        return new DomainAuditMetaObjectHandler();
    }
}

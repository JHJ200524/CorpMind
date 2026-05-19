package org.nageoffer.corpmind.gray.config;

import org.nageoffer.corpmind.gray.core.GrayDecisionService;
import org.nageoffer.corpmind.gray.support.DefaultGrayDecisionService;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

/**
 * 灰度组件自动装配。
 */
@AutoConfiguration
@EnableConfigurationProperties(GrayProperties.class)
public class GrayAutoConfiguration {

    /** 默认配置驱动的灰度决策实现。 */
    @Bean
    @ConditionalOnMissingBean
    public GrayDecisionService grayDecisionService(GrayProperties grayProperties, Environment environment) {
        return new DefaultGrayDecisionService(grayProperties, environment);
    }
}

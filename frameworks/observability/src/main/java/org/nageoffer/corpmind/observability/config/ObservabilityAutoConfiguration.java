package org.nageoffer.corpmind.observability.config;

import io.micrometer.core.instrument.MeterRegistry;
import org.nageoffer.corpmind.observability.CorpmindMetrics;
import org.nageoffer.corpmind.observability.filter.ReactiveRequestMetadataWebFilter;
import org.nageoffer.corpmind.observability.filter.ServletRequestMetadataFilter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * 可观测性自动装配：指标工具、请求元数据过滤器（Servlet / Reactive）。
 */
@AutoConfiguration
public class ObservabilityAutoConfiguration {

    /** 带请求维度标签的指标门面。 */
    @Bean
    @ConditionalOnMissingBean
    public CorpmindMetrics corpmindMetrics(MeterRegistry meterRegistry) {
        return new CorpmindMetrics(meterRegistry);
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = Type.SERVLET)
    @ConditionalOnClass(name = {
            "jakarta.servlet.Filter",
            "org.springframework.boot.web.servlet.FilterRegistrationBean"
    })
    /** Servlet 栈可观测性过滤器注册。 */
    static class ServletObservabilityConfiguration {

        @Bean
        FilterRegistrationBean<ServletRequestMetadataFilter> servletRequestMetadataFilter() {
            FilterRegistrationBean<ServletRequestMetadataFilter> bean = new FilterRegistrationBean<>();
            bean.setFilter(new ServletRequestMetadataFilter());
            bean.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
            bean.addUrlPatterns("/*");
            return bean;
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = Type.REACTIVE)
    /** WebFlux 栈可观测性 WebFilter。 */
    static class ReactiveObservabilityConfiguration {

        @Bean
        ReactiveRequestMetadataWebFilter reactiveRequestMetadataWebFilter() {
            return new ReactiveRequestMetadataWebFilter();
        }
    }
}

package org.nageoffer.corpmind.user.config;

import javax.sql.DataSource;
import org.nageoffer.corpmind.user.filter.ReactiveUserTransmitFilter;
import org.nageoffer.corpmind.user.filter.UserTransmitFilter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@AutoConfiguration
public class UserAutoConfiguration {

    @Bean
    @ConditionalOnBean(DataSource.class)
    DomainContextInitializer domainContextInitializer(DataSource dataSource) {
        return new DomainContextInitializer(dataSource);
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = Type.SERVLET)
    @ConditionalOnClass(name = {
            "jakarta.servlet.Filter",
            "org.springframework.boot.web.servlet.FilterRegistrationBean"
    })
    static class ServletUserConfiguration {

        @Bean
        FilterRegistrationBean<UserTransmitFilter> globalUserTransmitFilter() {
            FilterRegistrationBean<UserTransmitFilter> registration = new FilterRegistrationBean<>();
            registration.setFilter(new UserTransmitFilter());
            registration.addUrlPatterns("/*");
            registration.setOrder(100);
            return registration;
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = Type.REACTIVE)
    static class ReactiveUserConfiguration {

        @Bean
        ReactiveUserTransmitFilter reactiveUserTransmitFilter() {
            return new ReactiveUserTransmitFilter();
        }
    }
}

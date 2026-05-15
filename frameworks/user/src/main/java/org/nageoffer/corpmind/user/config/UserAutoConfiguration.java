package org.nageoffer.corpmind.user.config;

import javax.sql.DataSource;
import org.nageoffer.corpmind.user.filter.ReactiveUserTransmitFilter;
import org.nageoffer.corpmind.user.filter.UserTransmitFilter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
public class UserAutoConfiguration {

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    public FilterRegistrationBean<UserTransmitFilter> globalUserTransmitFilter() {
        FilterRegistrationBean<UserTransmitFilter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new UserTransmitFilter());
        registration.addUrlPatterns("/*");
        registration.setOrder(100);
        return registration;
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
    public ReactiveUserTransmitFilter reactiveUserTransmitFilter() {
        return new ReactiveUserTransmitFilter();
    }

    @Bean
    @ConditionalOnBean(DataSource.class)
    public DomainContextInitializer domainContextInitializer(DataSource dataSource) {
        return new DomainContextInitializer(dataSource);
    }
}

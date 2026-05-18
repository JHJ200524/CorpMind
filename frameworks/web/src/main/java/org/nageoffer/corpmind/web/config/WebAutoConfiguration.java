package org.nageoffer.corpmind.web.config;

import org.nageoffer.corpmind.web.GlobalExceptionHandler;
import org.nageoffer.corpmind.web.ReactiveGlobalExceptionHandler;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@AutoConfiguration
public class WebAutoConfiguration {

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = Type.SERVLET)
    @ConditionalOnClass(name = "jakarta.servlet.http.HttpServletRequest")
    static class ServletWebConfiguration {

        @Bean
        @ConditionalOnMissingBean
        GlobalExceptionHandler globalExceptionHandler() {
            return new GlobalExceptionHandler();
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = Type.REACTIVE)
    static class ReactiveWebConfiguration {

        @Bean
        @ConditionalOnMissingBean
        ReactiveGlobalExceptionHandler reactiveGlobalExceptionHandler() {
            return new ReactiveGlobalExceptionHandler();
        }
    }
}

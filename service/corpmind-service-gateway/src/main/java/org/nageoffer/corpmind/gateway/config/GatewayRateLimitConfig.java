package org.nageoffer.corpmind.gateway.config;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;



@Configuration
public class GatewayRateLimitConfig {

    @Bean
    public KeyResolver clientIpKeyResolver() {
        return exchange -> {
            String hostAddress = exchange.getRequest()
                    .getRemoteAddress() != null
                    ? exchange.getRequest().getRemoteAddress().getAddress().getHostAddress()
                    : "unknown";
            return reactor.core.publisher.Mono.just(hostAddress);
        };
    }
}
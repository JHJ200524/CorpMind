package org.nageoffer.corpmind.gateway.bootstrap.web.filter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.nageoffer.corpmind.gateway.config.FilterOrders;
import org.nageoffer.corpmind.gateway.security.client.TokenIntrospectionClient;
import org.nageoffer.corpmind.gateway.security.filter.GatewayAuthenticationFilter;
import org.nageoffer.corpmind.gateway.security.filter.HeaderSanitizingFilter;
import org.nageoffer.corpmind.gateway.security.permission.RouteAuthorizationService;
import org.nageoffer.corpmind.gateway.traffic.filter.ChatConcurrencyWebFilter;
import org.nageoffer.corpmind.gateway.traffic.filter.GatewayRateLimitWebFilter;
import org.nageoffer.corpmind.gateway.traffic.filter.RateLimitResponseWriter;
import org.nageoffer.corpmind.gateway.traffic.concurrency.ChatConcurrencyApplicationService;
import org.nageoffer.corpmind.gateway.traffic.limiter.GatewayRateLimitApplicationService;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

class GatewayWebFilterContractTest {

    @Test
    void shouldBypassAuthenticationForPublicAuthEndpoints() {
        GatewayAuthenticationFilter filter = new GatewayAuthenticationFilter(
                mock(TokenIntrospectionClient.class),
                mock(RouteAuthorizationService.class)
        );
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/v1/auth/login").build()
        );

        filter.filter(exchange, ignored -> Mono.empty()).block();

        assertThat(exchange.getResponse().getStatusCode()).isNull();
    }

    @Test
    void shouldKeepGlobalFilterOrderContractsStable() {
        HeaderSanitizingFilter sanitizingFilter = new HeaderSanitizingFilter();
        GatewayRateLimitWebFilter rateLimitFilter = new GatewayRateLimitWebFilter(
                mock(GatewayRateLimitApplicationService.class),
                new RateLimitResponseWriter(new ObjectMapper())
        );
        ChatConcurrencyWebFilter concurrencyFilter = new ChatConcurrencyWebFilter(
                mock(ChatConcurrencyApplicationService.class),
                new RateLimitResponseWriter(new ObjectMapper())
        );

        assertThat(sanitizingFilter.getOrder()).isEqualTo(FilterOrders.HEADER_SANITIZE);
        assertThat(rateLimitFilter.getOrder()).isEqualTo(FilterOrders.RATE_LIMIT);
        assertThat(concurrencyFilter.getOrder()).isEqualTo(FilterOrders.CONCURRENCY);
        assertThat(rateLimitFilter.getOrder()).isLessThan(concurrencyFilter.getOrder());
    }

    @Test
    void shouldKeepUnauthorizedRequestsRejected() {
        GatewayAuthenticationFilter filter = new GatewayAuthenticationFilter(
                mock(TokenIntrospectionClient.class),
                mock(RouteAuthorizationService.class)
        );
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/knowledge-bases").build()
        );

        filter.filter(exchange, ignored -> Mono.empty()).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}

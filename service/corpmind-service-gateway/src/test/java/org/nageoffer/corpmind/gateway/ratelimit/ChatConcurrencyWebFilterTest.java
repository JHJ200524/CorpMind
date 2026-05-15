package org.nageoffer.corpmind.gateway.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.nageoffer.corpmind.gateway.config.GatewayRateLimitProperties;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

class ChatConcurrencyWebFilterTest {

    @Test
    void shouldReturnTooManyRequestsWhenUserConcurrencyExceeded() {
        GatewayRateLimitProperties properties = new GatewayRateLimitProperties();
        ChatConcurrencyRedisScriptExecutor executor = mock(ChatConcurrencyRedisScriptExecutor.class);
        KeyResolver keyResolver = exchange -> Mono.just("uid:u-1");
        ChatConcurrencyWebFilter filter = new ChatConcurrencyWebFilter(
                properties,
                matcher(properties),
                keyResolver,
                new PermitIdGenerator(),
                executor,
                new RateLimitResponseWriter(new ObjectMapper()),
                new RateLimitMetrics(new io.micrometer.core.instrument.simple.SimpleMeterRegistry())
        );
        when(executor.acquire("permit-1", "uid:u-1", "/api/chat/stream"))
                .thenReturn(Mono.just(ChatConcurrencyRedisScriptExecutor.AcquireResult.blocked("user", 3, 20)));
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/chat/stream")
                        .header("X-Request-ID", "permit-1")
                        .build()
        );

        filter.filter(exchange, passthroughChain()).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void shouldReleasePermitAfterRequestCompletes() {
        GatewayRateLimitProperties properties = new GatewayRateLimitProperties();
        ChatConcurrencyRedisScriptExecutor executor = mock(ChatConcurrencyRedisScriptExecutor.class);
        KeyResolver keyResolver = exchange -> Mono.just("uid:u-1");
        ChatConcurrencyWebFilter filter = new ChatConcurrencyWebFilter(
                properties,
                matcher(properties),
                keyResolver,
                new PermitIdGenerator(),
                executor,
                new RateLimitResponseWriter(new ObjectMapper()),
                new RateLimitMetrics(new io.micrometer.core.instrument.simple.SimpleMeterRegistry())
        );
        ChatConcurrencyRedisScriptExecutor.PermitLease lease = new ChatConcurrencyRedisScriptExecutor.PermitLease("permit-2", "uid:u-1");
        when(executor.acquire("permit-2", "uid:u-1", "/api/chat/stream"))
                .thenReturn(Mono.just(ChatConcurrencyRedisScriptExecutor.AcquireResult.allowed(lease, 1, 1)));
        when(executor.release(lease)).thenReturn(Mono.empty());
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/chat/stream")
                        .header("X-Request-ID", "permit-2")
                        .build()
        );

        filter.filter(exchange, passthroughChain()).block();

        verify(executor, times(1)).release(lease);
    }

    private RateLimitPolicyMatcher matcher(GatewayRateLimitProperties properties) {
        GatewayRateLimitProperties.RateLimitPolicyProperties chat = new GatewayRateLimitProperties.RateLimitPolicyProperties();
        chat.setReplenishRate(2);
        chat.setBurstCapacity(6);
        properties.getPolicies().put("chat-submit", chat);
        return new RateLimitPolicyMatcher(properties);
    }

    private WebFilterChain passthroughChain() {
        return exchange -> Mono.empty();
    }
}

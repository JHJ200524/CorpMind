package org.nageoffer.corpmind.gateway.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

class RateLimitResponseWriterTest {

    @Test
    void shouldWriteTooManyRequestsBodyAndHeader() {
        RateLimitResponseWriter writer = new RateLimitResponseWriter(new ObjectMapper());
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/chat/stream").build());

        writer.writeTooManyRequests(exchange, "CHAT_QPS", "user", 6, 1).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(exchange.getResponse().getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo("1");
        String body = exchange.getResponse().getBodyAsString().block();
        assertThat(body).contains("\"code\":\"429\"");
        assertThat(body).contains("\"policy\":\"CHAT_QPS\"");
        assertThat(body).contains("\"retryAfterSeconds\":1");
    }
}

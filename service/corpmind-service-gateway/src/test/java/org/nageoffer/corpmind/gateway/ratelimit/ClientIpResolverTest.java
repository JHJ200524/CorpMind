package org.nageoffer.corpmind.gateway.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetSocketAddress;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.nageoffer.corpmind.gateway.config.GatewayRateLimitProperties;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;

class ClientIpResolverTest {

    @Test
    void shouldUseFirstForwardedForAddress() {
        GatewayRateLimitProperties properties = new GatewayRateLimitProperties();
        properties.setTrustedProxyHeaders(List.of("X-Forwarded-For", "X-Real-IP"));
        ClientIpResolver resolver = new ClientIpResolver(properties);
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/auth/login")
                .header("X-Forwarded-For", " 203.0.113.8 , 10.0.0.1")
                .header("X-Real-IP", "198.51.100.4")
                .remoteAddress(new InetSocketAddress("127.0.0.1", 18080))
                .build();

        assertThat(resolver.resolve(request)).isEqualTo("203.0.113.8");
    }

    @Test
    void shouldIgnoreUnknownAndFallbackToRemoteAddress() {
        GatewayRateLimitProperties properties = new GatewayRateLimitProperties();
        ClientIpResolver resolver = new ClientIpResolver(properties);
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/auth/login")
                .header("X-Forwarded-For", "unknown")
                .remoteAddress(new InetSocketAddress("127.0.0.2", 18080))
                .build();

        assertThat(resolver.resolve(request)).isEqualTo("127.0.0.2");
    }
}

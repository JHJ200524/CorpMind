package org.nageoffer.corpmind.gateway.security.filter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.nageoffer.corpmind.gateway.security.client.TokenIntrospectionClient;
import org.nageoffer.corpmind.gateway.security.model.AccessTokenPrincipal;
import org.nageoffer.corpmind.gateway.security.permission.RouteAuthorizationService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

class GatewayAuthenticationFilterTest {

    @Test
    void shouldRejectMissingBearerToken() {
        GatewayAuthenticationFilter filter = new GatewayAuthenticationFilter(
                mock(TokenIntrospectionClient.class),
                mock(RouteAuthorizationService.class)
        );
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/knowledge-bases").build()
        );

        filter.filter(exchange, passthroughChain()).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void shouldInjectTrustedHeadersAfterAuthentication() {
        TokenIntrospectionClient introspectionClient = mock(TokenIntrospectionClient.class);
        RouteAuthorizationService routeAuthorizationService = mock(RouteAuthorizationService.class);
        AccessTokenPrincipal principal = AccessTokenPrincipal.builder()
                .userId("1001")
                .username("admin")
                .displayName("Admin")
                .domainId("1")
                .deptId("dept-1")
                .roleCodes(List.of("SYSTEM_ADMIN"))
                .tokenVersion(3L)
                .jti("jti-1")
                .build();
        when(introspectionClient.introspect("token-1")).thenReturn(Mono.just(principal));
        when(routeAuthorizationService.isAllowed("/api/v1/knowledge-bases", "GET", List.of("SYSTEM_ADMIN")))
                .thenReturn(true);
        GatewayAuthenticationFilter filter = new GatewayAuthenticationFilter(introspectionClient, routeAuthorizationService);
        CapturingChain chain = new CapturingChain();
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/knowledge-bases")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-1")
                        .build()
        );

        filter.filter(exchange, chain).block();

        assertThat(chain.capturedExchange).isNotNull();
        assertThat(chain.capturedExchange.getRequest().getHeaders().getFirst("X-User-ID")).isEqualTo("1001");
        assertThat(chain.capturedExchange.getRequest().getHeaders().getFirst("X-Domain-ID")).isEqualTo("1");
        assertThat(chain.capturedExchange.getRequest().getHeaders().getFirst("X-Dept-ID")).isEqualTo("dept-1");
        assertThat(chain.capturedExchange.getRequest().getHeaders().getFirst("X-Role-Codes")).isEqualTo("SYSTEM_ADMIN");
        assertThat(chain.capturedExchange.getRequest().getHeaders().getFirst("X-Request-ID")).isNotBlank();
        assertThat(exchange.getResponse().getHeaders().getFirst("X-Request-ID")).isNotBlank();
    }

    @Test
    void shouldReturnForbiddenWhenRbacRejectsRoute() {
        TokenIntrospectionClient introspectionClient = mock(TokenIntrospectionClient.class);
        RouteAuthorizationService routeAuthorizationService = mock(RouteAuthorizationService.class);
        AccessTokenPrincipal principal = AccessTokenPrincipal.builder()
                .userId("1001")
                .username("editor")
                .displayName("Editor")
                .domainId("1")
                .deptId("dept-1")
                .roleCodes(List.of("USER"))
                .tokenVersion(1L)
                .jti("jti-2")
                .build();
        when(introspectionClient.introspect("token-2")).thenReturn(Mono.just(principal));
        when(routeAuthorizationService.isAllowed("/api/admin/users", "GET", List.of("USER"))).thenReturn(false);
        GatewayAuthenticationFilter filter = new GatewayAuthenticationFilter(introspectionClient, routeAuthorizationService);
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-2")
                        .build()
        );

        filter.filter(exchange, passthroughChain()).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    private WebFilterChain passthroughChain() {
        return exchange -> Mono.empty();
    }

    private static final class CapturingChain implements WebFilterChain {

        private ServerWebExchange capturedExchange;

        @Override
        public Mono<Void> filter(ServerWebExchange exchange) {
            this.capturedExchange = exchange;
            return Mono.empty();
        }
    }
}

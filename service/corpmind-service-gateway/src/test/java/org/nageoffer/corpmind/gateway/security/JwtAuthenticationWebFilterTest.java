package org.nageoffer.corpmind.gateway.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.nageoffer.corpmind.gateway.model.GatewayUserPrincipal;
import org.nageoffer.corpmind.gateway.service.AuthService;
import org.nageoffer.corpmind.gateway.service.RouteAuthorizationService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

class JwtAuthenticationWebFilterTest {

    @Test
    void shouldRejectMissingBearerToken() {
        JwtAuthenticationWebFilter filter = new JwtAuthenticationWebFilter(mock(AuthService.class), mock(RouteAuthorizationService.class));
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/kbs").build());

        filter.filter(exchange, passthroughChain()).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void shouldInjectTrustedHeadersAfterAuthentication() {
        AuthService authService = mock(AuthService.class);
        RouteAuthorizationService routeAuthorizationService = mock(RouteAuthorizationService.class);
        GatewayUserPrincipal principal = GatewayUserPrincipal.builder()
                .userId("u-1")
                .username("admin")
                .displayName("Admin")
                .domainId("d-1")
                .deptId("dept-1")
                .roleCodes(List.of("SYSTEM_ADMIN"))
                .tokenVersion(3L)
                .jti("jti-1")
                .build();
        when(authService.parseCurrentUser("token-1")).thenReturn(principal);
        when(routeAuthorizationService.isAllowed("/api/kbs", "GET", List.of("SYSTEM_ADMIN"))).thenReturn(true);
        JwtAuthenticationWebFilter filter = new JwtAuthenticationWebFilter(authService, routeAuthorizationService);
        CapturingChain chain = new CapturingChain();
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/kbs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer token-1")
                        .build()
        );

        filter.filter(exchange, chain).block();

        assertThat(chain.capturedExchange).isNotNull();
        assertThat(chain.capturedExchange.getRequest().getHeaders().getFirst("X-User-ID")).isEqualTo("u-1");
        assertThat(chain.capturedExchange.getRequest().getHeaders().getFirst("X-Domain-ID")).isEqualTo("d-1");
        assertThat(chain.capturedExchange.getRequest().getHeaders().getFirst("X-Dept-ID")).isEqualTo("dept-1");
        assertThat(chain.capturedExchange.getRequest().getHeaders().getFirst("X-Role-Codes")).isEqualTo("SYSTEM_ADMIN");
        assertThat(chain.capturedExchange.getRequest().getHeaders().getFirst("X-Request-ID")).isNotBlank();
        assertThat(exchange.getResponse().getHeaders().getFirst("X-Request-ID")).isNotBlank();
    }

    @Test
    void shouldReturnForbiddenWhenRbacRejectsRoute() {
        AuthService authService = mock(AuthService.class);
        RouteAuthorizationService routeAuthorizationService = mock(RouteAuthorizationService.class);
        GatewayUserPrincipal principal = GatewayUserPrincipal.builder()
                .userId("u-1")
                .username("editor")
                .displayName("Editor")
                .domainId("d-1")
                .deptId("dept-1")
                .roleCodes(List.of("USER"))
                .tokenVersion(1L)
                .jti("jti-2")
                .build();
        when(authService.parseCurrentUser("token-2")).thenReturn(principal);
        when(routeAuthorizationService.isAllowed("/api/admin/users", "GET", List.of("USER"))).thenReturn(false);
        JwtAuthenticationWebFilter filter = new JwtAuthenticationWebFilter(authService, routeAuthorizationService);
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

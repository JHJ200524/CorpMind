package org.nageoffer.corpmind.gateway.bootstrap.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.nageoffer.corpmind.gateway.auth.infrastructure.config.GatewayAuthProperties;
import org.nageoffer.corpmind.gateway.config.GatewayAuthGrpcProperties;
import org.nageoffer.corpmind.gateway.config.GatewaySecurityProperties;
import org.nageoffer.corpmind.gateway.route.config.GatewayRouteProperties;
import org.nageoffer.corpmind.gateway.traffic.config.GatewayRateLimitProperties;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

class GatewayPropertiesBindingTest {

    @Test
    void shouldBindLegacyAuthPropertiesWithGrpcDiscoveryAndRoutePermissions() {
        GatewayAuthProperties properties = bind(
                "corpmind.gateway.auth",
                GatewayAuthProperties.class,
                Map.of(
                        "corpmind.gateway.auth.grpc.service-id", "corpmind-service-auth",
                        "corpmind.gateway.auth.grpc.metadata-port-key", "grpc.port",
                        "corpmind.gateway.auth.grpc.default-port", "9083",
                        "corpmind.gateway.auth.route-permissions.redis-channel", "auth:route-permissions:invalidate",
                        "corpmind.gateway.auth.route-permissions.rules[0].id", "kb-api",
                        "corpmind.gateway.auth.route-permissions.rules[0].path-pattern", "/api/v1/knowledge-bases/**",
                        "corpmind.gateway.auth.route-permissions.rules[0].methods[0]", "GET",
                        "corpmind.gateway.auth.route-permissions.rules[0].any-role[0]", "USER"
                )
        );

        assertThat(properties.getGrpc().getServiceId()).isEqualTo("corpmind-service-auth");
        assertThat(properties.getRoutePermissions().getRules()).hasSize(1);
    }

    @Test
    void shouldPreferNewSecurityPrefixOverLegacyWhenBothConfigured() {
        GatewaySecurityProperties securityProperties = bind(
                "corpmind.gateway.security",
                GatewaySecurityProperties.class,
                Map.of(
                        "corpmind.gateway.security.route-permissions.redis-channel", "security:invalidate",
                        "corpmind.gateway.security.route-permissions.rules[0].id", "from-security"
                )
        );

        assertThat(securityProperties.getRoutePermissions().getRedisChannel()).isEqualTo("security:invalidate");
        assertThat(securityProperties.getRoutePermissions().getRules().get(0).getId()).isEqualTo("from-security");
    }

    @Test
    void shouldBindAuthGrpcPropertiesWithDedicatedPrefix() {
        GatewayAuthGrpcProperties properties = bind(
                "corpmind.gateway.auth-grpc",
                GatewayAuthGrpcProperties.class,
                Map.of(
                        "corpmind.gateway.auth-grpc.service-id", "custom-auth",
                        "corpmind.gateway.auth-grpc.default-port", "9093"
                )
        );

        assertThat(properties.getServiceId()).isEqualTo("custom-auth");
        assertThat(properties.getDefaultPort()).isEqualTo(9093);
    }

    @Test
    void shouldBindRateLimitPropertiesWithExistingPrefix() {
        GatewayRateLimitProperties properties = bind(
                "corpmind.gateway.rate-limit",
                GatewayRateLimitProperties.class,
                Map.of(
                        "corpmind.gateway.rate-limit.enabled", "true",
                        "corpmind.gateway.rate-limit.trusted-proxy-headers[0]", "X-Forwarded-For",
                        "corpmind.gateway.rate-limit.policies.chat-submit.replenish-rate", "2",
                        "corpmind.gateway.rate-limit.policies.chat-submit.burst-capacity", "6",
                        "corpmind.gateway.rate-limit.concurrency.chat.per-user", "4"
                )
        );

        assertThat(properties.isEnabled()).isTrue();
        assertThat(properties.getPolicies().get("chat-submit").getReplenishRate()).isEqualTo(2);
        assertThat(properties.getConcurrency().getChat().getPerUser()).isEqualTo(4);
    }

    @Test
    void shouldBindRoutePropertiesWithLegacyUriFieldsAndDefinitions() {
        GatewayRouteProperties properties = bind(
                "corpmind.gateway.routes",
                GatewayRouteProperties.class,
                Map.of(
                        "corpmind.gateway.routes.auth-uri", "lb://corpmind-service-auth",
                        "corpmind.gateway.routes.chat-bff-uri", "lb://corpmind-service-chat-bff",
                        "corpmind.gateway.routes.ingestion-orch-uri", "lb://corpmind-service-ingestion-orch",
                        "corpmind.gateway.routes.definitions[0].id", "chat-bff-route",
                        "corpmind.gateway.routes.definitions[0].route-key", "chat-bff",
                        "corpmind.gateway.routes.definitions[0].uri", "lb://corpmind-service-chat-bff",
                        "corpmind.gateway.routes.definitions[0].gray-enabled", "true",
                        "corpmind.gateway.routes.definitions[0].paths[0]", "/api/v1/chat/**"
                )
        );

        assertThat(properties.getAuthUri()).isEqualTo("lb://corpmind-service-auth");
        assertThat(properties.getDefinitions()).hasSize(1);
        assertThat(properties.getDefinitions().get(0).getRouteKey()).isEqualTo("chat-bff");
    }

    private <T> T bind(String prefix, Class<T> type, Map<String, String> values) {
        return new Binder(new MapConfigurationPropertySource(values))
                .bind(prefix, Bindable.of(type))
                .orElseThrow(() -> new IllegalStateException("Failed to bind " + prefix));
    }
}

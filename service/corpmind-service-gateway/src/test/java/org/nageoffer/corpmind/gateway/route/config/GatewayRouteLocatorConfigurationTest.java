package org.nageoffer.corpmind.gateway.route.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.nageoffer.corpmind.gateway.route.filter.GrayRouteGatewayFilter;
import org.nageoffer.corpmind.gateway.route.resolver.GrayRouteResolver;
import org.springframework.cloud.gateway.handler.predicate.PathRoutePredicateFactory;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.support.GenericApplicationContext;

class GatewayRouteLocatorConfigurationTest {

    @Test
    void shouldRegisterLoadBalancedRoutesFromDefinitions() {
        GenericApplicationContext applicationContext = new GenericApplicationContext();
        applicationContext.registerBean(PathRoutePredicateFactory.class);
        applicationContext.refresh();

        GatewayRouteProperties properties = new GatewayRouteProperties();
        properties.setDefinitions(List.of(
                definition("auth-service", "auth", List.of("/api/v1/auth/**"), properties.getAuthUri(), false),
                definition("chat-bff-route", "chat-bff", List.of("/api/v1/chat/**"), properties.getChatBffUri(), true),
                definition("ingestion-orch-route", "ingestion-orch", List.of("/api/v1/ingestion/tasks/**"), properties.getIngestionOrchUri(), true)
        ));

        GrayRouteGatewayFilter grayRouteGatewayFilter = new GrayRouteGatewayFilter(mock(GrayRouteResolver.class));
        RouteLocatorBuilder builder = new RouteLocatorBuilder(applicationContext);
        RouteLocator routeLocator = new GatewayRouteLocatorConfiguration()
                .gatewayRoutes(builder, properties, grayRouteGatewayFilter);
        Map<String, String> routeUris = routeLocator.getRoutes()
                .collectMap(Route::getId, route -> route.getUri().toString())
                .block();

        assertThat(routeUris).containsEntry("auth-service", "lb://corpmind-service-auth");
        assertThat(routeUris).containsEntry("chat-bff-route", "lb://corpmind-service-chat-bff");
        assertThat(routeUris).containsEntry("ingestion-orch-route", "lb://corpmind-service-ingestion-orch");

        applicationContext.close();
    }

    private static GatewayRouteProperties.RouteDefinition definition(String id,
                                                                     String routeKey,
                                                                     List<String> paths,
                                                                     String uri,
                                                                     boolean grayEnabled) {
        GatewayRouteProperties.RouteDefinition definition = new GatewayRouteProperties.RouteDefinition();
        definition.setId(id);
        definition.setRouteKey(routeKey);
        definition.setPaths(paths);
        definition.setUri(uri);
        definition.setGrayEnabled(grayEnabled);
        return definition;
    }
}

package org.nageoffer.corpmind.gateway.route.resolver;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.nageoffer.corpmind.gray.core.GrayDecisionService;

class GrayRouteResolverTest {

    @Test
    void shouldResolveUsingRouteKey() {
        GrayDecisionService grayDecisionService = mock(GrayDecisionService.class);
        GrayRouteResolver resolver = new GrayRouteResolver(grayDecisionService);
        when(grayDecisionService.resolveGatewayUri(any(), any(), any()))
                .thenReturn("http://gray-chat-bff");

        var decision = resolver.resolve(
                "chat-bff",
                "http://chat-bff",
                "d-1",
                "u-1",
                Map.of("X-Canary", "true")
        );

        assertThat(decision.routeKey()).isEqualTo("chat-bff");
        assertThat(decision.defaultUri()).isEqualTo("http://chat-bff");
        assertThat(decision.resolvedUri()).isEqualTo("http://gray-chat-bff");
    }
}

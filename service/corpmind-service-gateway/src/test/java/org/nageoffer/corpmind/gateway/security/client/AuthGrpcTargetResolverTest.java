package org.nageoffer.corpmind.gateway.security.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.nageoffer.corpmind.gateway.config.GatewayAuthGrpcProperties;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.loadbalancer.LoadBalancerClient;

class AuthGrpcTargetResolverTest {

    @Test
    void shouldResolveGrpcPortFromMetadata() {
        GatewayAuthGrpcProperties properties = new GatewayAuthGrpcProperties();
        LoadBalancerClient loadBalancerClient = mock(LoadBalancerClient.class);
        ServiceInstance serviceInstance = new DefaultServiceInstance(
                "auth-1",
                "corpmind-service-auth",
                "127.0.0.1",
                8083,
                false,
                Map.of("grpc.port", "19083")
        );
        when(loadBalancerClient.choose("corpmind-service-auth")).thenReturn(serviceInstance);

        AuthGrpcTargetResolver resolver = new AuthGrpcTargetResolver(loadBalancerClient, properties);
        AuthGrpcTargetResolver.GrpcTarget target = resolver.resolve();

        assertThat(target.host()).isEqualTo("127.0.0.1");
        assertThat(target.port()).isEqualTo(19083);
    }

    @Test
    void shouldFallbackToDefaultPortWhenMetadataMissing() {
        GatewayAuthGrpcProperties properties = new GatewayAuthGrpcProperties();
        properties.setDefaultPort(9083);
        LoadBalancerClient loadBalancerClient = mock(LoadBalancerClient.class);
        ServiceInstance serviceInstance = new DefaultServiceInstance(
                "auth-1",
                "corpmind-service-auth",
                "127.0.0.1",
                8083,
                false
        );
        when(loadBalancerClient.choose("corpmind-service-auth")).thenReturn(serviceInstance);

        AuthGrpcTargetResolver resolver = new AuthGrpcTargetResolver(loadBalancerClient, properties);

        assertThat(resolver.resolve().port()).isEqualTo(9083);
    }
}

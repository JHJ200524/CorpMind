package org.nageoffer.corpmind.gateway.security.client;

import lombok.RequiredArgsConstructor;
import org.nageoffer.corpmind.gateway.config.GatewayAuthGrpcProperties;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.loadbalancer.LoadBalancerClient;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 通过 Spring Cloud LoadBalancer 解析 Auth 服务 gRPC 主机与端口。
 */
@Component
@RequiredArgsConstructor
public class AuthGrpcTargetResolver {

    private final LoadBalancerClient loadBalancerClient;
    private final GatewayAuthGrpcProperties properties;

    /**
     * <p><b>方法职责：</b>为每次 gRPC 内省选出可用的 Auth 实例端点。</p>
     * <p><b>执行链路：</b>{@code loadBalancerClient.choose(serviceId)} → 读 metadata {@code grpc.port} → 缺省 {@link GatewayAuthGrpcProperties#getDefaultPort()}。</p>
     * <p><b>异常兜底：</b>无实例时 {@link IllegalStateException}，由上层过滤器转为 401。</p>
     * <p><b>返回含义：</b>{@link GrpcTarget} 供 {@link } 使用。</p>
     */
    public GrpcTarget resolve() {
        ServiceInstance instance = loadBalancerClient.choose(properties.getServiceId());
        if (instance == null) {
            throw new IllegalStateException("No auth service instance available: " + properties.getServiceId());
        }
        String metadataPort = instance.getMetadata().get(properties.getMetadataPortKey());
        int port = StringUtils.hasText(metadataPort) ? Integer.parseInt(metadataPort) : properties.getDefaultPort();
        return new GrpcTarget(instance.getHost(), port);
    }

    /** gRPC 连接目标：host + port。 */
    public record GrpcTarget(String host, int port) {
    }
}

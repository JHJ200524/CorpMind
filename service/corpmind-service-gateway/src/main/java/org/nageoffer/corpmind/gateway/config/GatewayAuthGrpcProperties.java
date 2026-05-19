package org.nageoffer.corpmind.gateway.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 网关访问 Auth 服务 gRPC 端点的发现配置。
 * <p>
 * 绑定前缀 {@code corpmind.gateway.auth-grpc}，也可嵌套在 {@code corpmind.gateway.auth.grpc} 下。
 * </p>
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "corpmind.gateway.auth-grpc")
public class GatewayAuthGrpcProperties {

    /** Nacos / LoadBalancer 中的 Auth 服务注册名。 */
    private String serviceId = "corpmind-service-auth";

    /** 实例元数据中存放 gRPC 端口的键名。 */
    private String metadataPortKey = "grpc.port";

    /** 元数据未配置端口时的默认 gRPC 端口。 */
    private int defaultPort = 9083;
}

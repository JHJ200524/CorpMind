package org.nageoffer.corpmind.auth.config;

import java.time.Duration;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Auth 服务配置，绑定前缀 {@code corpmind.auth}。
 */
@Data
@ConfigurationProperties(prefix = "corpmind.auth")
public class AuthServiceProperties {

    /** 未显式传 domain 时的默认租户 ID。 */
    private Long defaultDomainId = 1L;

    private Jwt jwt = new Jwt();

    private RefreshToken refreshToken = new RefreshToken();

    private Grpc grpc = new Grpc();

    /** JWT 签发参数。 */
    @Data
    public static class Jwt {

        /** iss 声明，解析时校验。 */
        private String issuer = "corpmind-service-auth";

        /** HMAC 密钥（生产环境须 ≥32 字节）。 */
        private String secret = "replace-with-at-least-32-byte-jwt-secret";

        /** Access Token 有效期。 */
        private Duration accessTokenTtl = Duration.ofHours(2);
    }

    /** Refresh Token 族与会话默认参数。 */
    @Data
    public static class RefreshToken {

        private Duration ttl = Duration.ofDays(30);

        private String defaultClientId = "corpmind-web";

        /** 默认设备标识，入库前会 SHA-256。 */
        private String defaultDeviceId = "default-device";
    }

    /** 内嵌 gRPC 服务端口（注册到 Nacos metadata）。 */
    @Data
    public static class Grpc {

        private int port = 9083;
    }
}

package org.nageoffer.corpmind.gateway.ratelimit;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.nageoffer.corpmind.gateway.config.GatewayRateLimitProperties;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 从反向代理头或 TCP 连接解析客户端 IP，供 IP 维度限流与未登录用户键使用。
 * <p>对 {@code X-Forwarded-For} 等多值头取第一个非 unknown 的 token。
 * </p>
 */
@Component
public class ClientIpResolver {

    /** 按配置顺序尝试的 HTTP 头名列表。 */
    private final List<String> trustedProxyHeaders;

    public ClientIpResolver(GatewayRateLimitProperties properties) {
        this.trustedProxyHeaders = List.copyOf(properties.getTrustedProxyHeaders());
    }

    /**
     * 解析本次请求的客户端 IP 字符串；无法解析时返回 {@code unknown}。
     */
    public String resolve(ServerHttpRequest request) {
        for (String header : trustedProxyHeaders) {
            String value = firstNonBlankToken(request.getHeaders().getFirst(header));
            if (StringUtils.hasText(value) && !"unknown".equalsIgnoreCase(value)) {
                return value;
            }
        }
        if (request.getRemoteAddress() != null && request.getRemoteAddress().getAddress() != null) {
            return request.getRemoteAddress().getAddress().getHostAddress();
        }
        if (request.getRemoteAddress() != null && StringUtils.hasText(request.getRemoteAddress().getHostString())) {
            return request.getRemoteAddress().getHostString();
        }
        return "unknown";
    }

    /**
     * 处理 {@code client, proxy1, proxy2} 形式，取最左侧客户端 IP。
     */
    private String firstNonBlankToken(String rawValue) {
        if (!StringUtils.hasText(rawValue)) {
            return null;
        }
        Optional<String> firstToken = Arrays.stream(rawValue.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .findFirst();
        return firstToken.orElse(null);
    }
}

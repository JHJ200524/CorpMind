package org.nageoffer.corpmind.gateway.traffic.support;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.nageoffer.corpmind.gateway.traffic.config.GatewayRateLimitProperties;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 网关边缘客户端 IP 解析器。
 */
@Component
public class ClientIpResolver {

    private final List<String> trustedProxyHeaders;

    public ClientIpResolver(GatewayRateLimitProperties properties) {
        this.trustedProxyHeaders = List.copyOf(properties.getTrustedProxyHeaders());
    }

    /**
     * <p><b>方法职责：</b>为 IP 维度限流/并发提供稳定客户端标识。</p>
     * <p><b>执行链路：</b>按配置顺序读代理头取第一个合法 token → 否则 {@code remoteAddress} → 否则 {@code unknown}。</p>
     * <p><b>异常兜底：</b>无；非法头值跳过继续下一来源。</p>
     * <p><b>返回含义：</b>非空 IP 字符串；{@code unknown} 表示无法解析（仍可作为限流键）。</p>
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
        return "unknown";
    }

    /** @return 逗号分隔头中的第一个非空 token。 */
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

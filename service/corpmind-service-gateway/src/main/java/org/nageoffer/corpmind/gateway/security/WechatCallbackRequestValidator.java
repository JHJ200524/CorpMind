package org.nageoffer.corpmind.gateway.security;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.List;
import org.nageoffer.corpmind.convention.exception.ClientException;
import org.nageoffer.corpmind.gateway.config.GatewayAuthProperties;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 微信 OAuth 浏览器回调的来源校验：可选按配置 IP 白名单限制 RemoteAddress。
 */
@Component
public class WechatCallbackRequestValidator {

    private final GatewayAuthProperties properties;

    public WechatCallbackRequestValidator(GatewayAuthProperties properties) {
        this.properties = properties;
    }

    public void validate(ServerHttpRequest request) {
        List<String> whitelist = properties.getOauth().getWechat().getCallbackIpWhitelist();
        // 1. 未配置白名单则跳过校验（开发环境常见）
        if (whitelist == null || whitelist.isEmpty()) {
            return;
        }
        // 2. 解析直连 IP（含 IPv4-mapped IPv6 归一化）
        String remoteIp = resolveRemoteIp(request);
        // 3. 不在白名单则拒绝回调
        if (!StringUtils.hasText(remoteIp) || whitelist.stream().noneMatch(remoteIp::equals)) {
            throw new ClientException("wechat callback source is not allowed");
        }
    }

    private String resolveRemoteIp(ServerHttpRequest request) {
        InetSocketAddress remoteAddress = request.getRemoteAddress();
        if (remoteAddress == null) {
            return null;
        }
        InetAddress address = remoteAddress.getAddress();
        if (address == null) {
            return remoteAddress.getHostString();
        }
        String ip = address.getHostAddress();
        if (ip != null && ip.startsWith("::ffff:")) {
            return ip.substring("::ffff:".length());
        }
        return ip;
    }
}

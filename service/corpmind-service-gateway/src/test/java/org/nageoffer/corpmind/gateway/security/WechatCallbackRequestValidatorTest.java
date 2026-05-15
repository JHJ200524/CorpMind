package org.nageoffer.corpmind.gateway.security;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetSocketAddress;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.nageoffer.corpmind.gateway.config.GatewayAuthProperties;
import org.nageoffer.corpmind.convention.exception.ClientException;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;

class WechatCallbackRequestValidatorTest {

    @Test
    void shouldAllowWhitelistedIp() {
        WechatCallbackRequestValidator validator = new WechatCallbackRequestValidator(propertiesWithWhitelist("127.0.0.1"));
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/auth/oauth/wechat/callback")
                .remoteAddress(new InetSocketAddress("127.0.0.1", 443))
                .build();

        assertThatCode(() -> validator.validate(request)).doesNotThrowAnyException();
    }

    @Test
    void shouldRejectNonWhitelistedIp() {
        WechatCallbackRequestValidator validator = new WechatCallbackRequestValidator(propertiesWithWhitelist("127.0.0.1"));
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/auth/oauth/wechat/callback")
                .remoteAddress(new InetSocketAddress("10.10.10.10", 443))
                .build();

        assertThatThrownBy(() -> validator.validate(request))
                .isInstanceOf(ClientException.class)
                .hasMessageContaining("wechat callback source is not allowed");
    }

    private GatewayAuthProperties propertiesWithWhitelist(String... ips) {
        GatewayAuthProperties properties = new GatewayAuthProperties();
        properties.getOauth().getWechat().setCallbackIpWhitelist(List.of(ips));
        return properties;
    }
}

package org.nageoffer.corpmind.gateway.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.nageoffer.corpmind.gateway.config.GatewayRateLimitProperties;
import org.springframework.http.HttpMethod;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;

class RateLimitPolicyMatcherTest {

    private final RateLimitPolicyMatcher matcher = new RateLimitPolicyMatcher(properties());

    @Test
    void shouldMatchAuthLoginIpPolicy() {
        MockServerHttpRequest request = MockServerHttpRequest.post("/api/v1/auth/login").build();

        RateLimitPolicyMatcher.MatchedPolicy policy = matcher.matchQpsPolicy(request).orElseThrow();

        assertThat(policy.limiterId()).isEqualTo("auth-login-ip");
        assertThat(policy.policyCode()).isEqualTo(RateLimitPolicyMatcher.POLICY_AUTH_LOGIN_IP);
        assertThat(policy.dimension()).isEqualTo("ip");
    }

    @Test
    void shouldMatchChatConcurrencyOnlyForGeneratingEndpoint() {
        assertThat(matcher.requiresChatConcurrency(MockServerHttpRequest.post("/api/chat/stream").build())).isTrue();
        assertThat(matcher.requiresChatConcurrency(MockServerHttpRequest.get("/api/chat/history").build())).isFalse();
    }

    @Test
    void shouldSkipExcludedOptionsRequests() {
        MockServerHttpRequest request = MockServerHttpRequest.method(HttpMethod.OPTIONS, "/api/chat/stream").build();

        assertThat(matcher.matchQpsPolicy(request)).isEmpty();
        assertThat(matcher.requiresChatConcurrency(request)).isFalse();
    }

    private GatewayRateLimitProperties properties() {
        GatewayRateLimitProperties properties = new GatewayRateLimitProperties();

        GatewayRateLimitProperties.RateLimitPolicyProperties authLogin = new GatewayRateLimitProperties.RateLimitPolicyProperties();
        authLogin.setReplenishRate(1);
        authLogin.setBurstCapacity(5);
        properties.getPolicies().put("auth-login-ip", authLogin);

        GatewayRateLimitProperties.RateLimitPolicyProperties authRefresh = new GatewayRateLimitProperties.RateLimitPolicyProperties();
        authRefresh.setReplenishRate(2);
        authRefresh.setBurstCapacity(10);
        properties.getPolicies().put("auth-refresh-ip", authRefresh);

        GatewayRateLimitProperties.RateLimitPolicyProperties authWechat = new GatewayRateLimitProperties.RateLimitPolicyProperties();
        authWechat.setReplenishRate(1);
        authWechat.setBurstCapacity(5);
        properties.getPolicies().put("auth-wechat-ip", authWechat);

        GatewayRateLimitProperties.RateLimitPolicyProperties chat = new GatewayRateLimitProperties.RateLimitPolicyProperties();
        chat.setReplenishRate(2);
        chat.setBurstCapacity(6);
        properties.getPolicies().put("chat-submit", chat);

        GatewayRateLimitProperties.RateLimitPolicyProperties crud = new GatewayRateLimitProperties.RateLimitPolicyProperties();
        crud.setReplenishRate(5);
        crud.setBurstCapacity(20);
        properties.getPolicies().put("crud-user", crud);

        GatewayRateLimitProperties.RateLimitPolicyProperties ingestion = new GatewayRateLimitProperties.RateLimitPolicyProperties();
        ingestion.setReplenishRate(2);
        ingestion.setBurstCapacity(10);
        properties.getPolicies().put("ingestion-admin-user", ingestion);
        return properties;
    }
}

package org.nageoffer.corpmind.gateway.traffic.limiter;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.nageoffer.corpmind.gateway.traffic.config.GatewayRateLimitProperties;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;

class RateLimitPolicyMatcherTest {

    @Test
    void shouldApplyChatQpsAndConcurrencyToBothChatEntrypoints() {
        RateLimitPolicyMatcher matcher = new RateLimitPolicyMatcher(properties());

        ServerHttpRequest stream = MockServerHttpRequest.post("/api/v1/chat").build();
        ServerHttpRequest completion = MockServerHttpRequest.post("/api/v1/chat/completions").build();

        assertThat(matcher.matchQpsPolicy(stream))
                .hasValueSatisfying(policy -> assertThat(policy.policyCode())
                        .isEqualTo(RateLimitPolicyMatcher.POLICY_CHAT_QPS));
        assertThat(matcher.requiresChatConcurrency(stream)).isTrue();

        assertThat(matcher.matchQpsPolicy(completion))
                .hasValueSatisfying(policy -> assertThat(policy.policyCode())
                        .isEqualTo(RateLimitPolicyMatcher.POLICY_CHAT_QPS));
        assertThat(matcher.requiresChatConcurrency(completion)).isTrue();
    }

    @Test
    void shouldApplyCrudQpsButNotChatConcurrencyToBffCrudPaths() {
        RateLimitPolicyMatcher matcher = new RateLimitPolicyMatcher(properties());

        assertCrudOnly(matcher, MockServerHttpRequest.get("/api/v1/conversations").build());
        assertCrudOnly(matcher, MockServerHttpRequest.get("/api/v1/knowledge-bases").build());
        assertCrudOnly(matcher, MockServerHttpRequest.post("/api/v1/feedback").build());
        assertCrudOnly(matcher, MockServerHttpRequest.get("/api/v1/audit-logs").build());
    }

    @Test
    void shouldApplyDedicatedIngestionPolicyBeforeKnowledgeBaseCrudPolicy() {
        RateLimitPolicyMatcher matcher = new RateLimitPolicyMatcher(properties());

        assertThat(matcher.matchQpsPolicy(MockServerHttpRequest.post("/api/v1/knowledge-bases/7/documents/upload").build()))
                .hasValueSatisfying(policy -> assertThat(policy.policyCode())
                        .isEqualTo(RateLimitPolicyMatcher.POLICY_INGESTION_ADMIN_USER));
        assertThat(matcher.matchQpsPolicy(MockServerHttpRequest.get("/api/v1/ingestion/tasks").build()))
                .hasValueSatisfying(policy -> assertThat(policy.policyCode())
                        .isEqualTo(RateLimitPolicyMatcher.POLICY_INGESTION_ADMIN_USER));
    }

    private static void assertCrudOnly(RateLimitPolicyMatcher matcher, ServerHttpRequest request) {
        assertThat(matcher.matchQpsPolicy(request))
                .hasValueSatisfying(policy -> assertThat(policy.policyCode())
                        .isEqualTo(RateLimitPolicyMatcher.POLICY_CRUD_USER));
        assertThat(matcher.requiresChatConcurrency(request)).isFalse();
    }

    private static GatewayRateLimitProperties properties() {
        GatewayRateLimitProperties properties = new GatewayRateLimitProperties();
        properties.setPolicies(Map.of(
                "chat-submit", policy(),
                "crud-user", policy(),
                "ingestion-admin-user", policy()
        ));
        return properties;
    }

    private static GatewayRateLimitProperties.RateLimitPolicyProperties policy() {
        GatewayRateLimitProperties.RateLimitPolicyProperties policy =
                new GatewayRateLimitProperties.RateLimitPolicyProperties();
        policy.setReplenishRate(10);
        policy.setBurstCapacity(20);
        return policy;
    }
}

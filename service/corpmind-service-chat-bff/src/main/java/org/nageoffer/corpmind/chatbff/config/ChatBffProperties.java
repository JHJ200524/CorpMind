package org.nageoffer.corpmind.chatbff.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Chat-BFF 业务配置，前缀 {@code corpmind.chat-bff}：下游 Agent-Runtime、Ingestion-Orch 的 baseUrl 等。
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "corpmind.chat-bff")
public class ChatBffProperties {

    private DownstreamProperties agentRuntime = new DownstreamProperties("http://localhost:8091");

    private DownstreamProperties ingestionOrch = new DownstreamProperties("http://localhost:8082");

    /** 单个下游 HTTP 服务根地址。 */
    @Getter
    @Setter
    public static class DownstreamProperties {

        private String baseUrl;

        public DownstreamProperties() {
        }

        public DownstreamProperties(String baseUrl) {
            this.baseUrl = baseUrl;
        }
    }
}

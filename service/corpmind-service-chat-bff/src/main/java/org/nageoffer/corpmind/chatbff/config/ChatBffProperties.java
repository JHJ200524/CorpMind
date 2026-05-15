package org.nageoffer.corpmind.chatbff.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Chat-BFF 可配置项，绑定前缀 {@code corpmind.chat-bff}。
 *
 * <p>示例（application.yml）：
 * <pre>
 * corpmind:
 *   chat-bff:
 *     agent-runtime:
 *       base-url: http://agent-runtime:8091
 *     ingestion-orch:
 *       base-url: http://ingestion-orch:8082
 * </pre>
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "corpmind.chat-bff")
public class ChatBffProperties {

    /**
     * Agent-Runtime 服务地址。
     * <p>默认 {@code http://localhost:8091}，用于 {@link ChatBffConfiguration#agentRuntimeWebClient()}。
     */
    private DownstreamProperties agentRuntime = new DownstreamProperties("http://localhost:8091");

    /**
     * 文档入库编排服务地址。
     * <p>默认 {@code http://localhost:8082}，用于 {@link ChatBffConfiguration#ingestionOrchWebClient()}。
     */
    private DownstreamProperties ingestionOrch = new DownstreamProperties("http://localhost:8082");

    /**
     * 单个下游 HTTP 服务的连接配置（当前仅 baseUrl，可扩展超时、连接池等）。
     */
    @Getter
    @Setter
    public static class DownstreamProperties {

        /**
         * 服务根 URL，不含路径后缀；WebClient 相对路径在此基础上拼接。
         * <p>Spring Boot 松散绑定支持 {@code base-url} 与 {@code baseUrl}。
         */
        private String baseUrl;

        /** 无参构造，供配置绑定框架反射使用。 */
        public DownstreamProperties() {
        }

        /**
         * 带默认 baseUrl 的构造，用于字段初始化默认值。
         *
         * @param baseUrl 下游服务根地址
         */
        public DownstreamProperties(String baseUrl) {
            // 写入默认或配置覆盖后的根 URL
            this.baseUrl = baseUrl;
        }
    }
}

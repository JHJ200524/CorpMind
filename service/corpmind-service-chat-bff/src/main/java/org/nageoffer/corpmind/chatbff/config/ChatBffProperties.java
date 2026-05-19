package org.nageoffer.corpmind.chatbff.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Chat-BFF 配置，绑定前缀 {@code corpmind.chat-bff}。
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "corpmind.chat-bff")
public class ChatBffProperties {

    /** Agent-Runtime 连接与超时配置。 */
    private AgentRuntime agentRuntime = new AgentRuntime();

    @Getter
    @Setter
    public static class AgentRuntime {

        private Grpc grpc = new Grpc();
    }

    @Getter
    @Setter
    public static class Grpc {

        /** gRPC 主机（或 K8s Service 名）。 */
        private String host = "127.0.0.1";

        /** gRPC 端口。 */
        private int port = 9091;

        /** 单次 RPC 截止时间（毫秒）。 */
        private long deadlineMs = 30000L;
    }
}

package org.nageoffer.corpmind.chatbff.config;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Chat-BFF 基础设施 Bean：Agent-Runtime gRPC 长连接通道。
 */
@Configuration
@EnableConfigurationProperties(ChatBffProperties.class)
public class ChatBffConfiguration {

    /**
     * <p><b>方法职责：</b>创建可复用的 Agent-Runtime {@link ManagedChannel}。</p>
     * <p><b>执行链路：</b>读取 {@link ChatBffProperties.AgentRuntime host/port → plaintext 通道。</p>
     * <p><b>异常兜底：</b>地址非法在首次 RPC 时失败。</p>
     * <p><b>返回含义：</b>容器销毁时 {@code shutdown} 的 channel Bean。</p>
     */
    @Bean(destroyMethod = "shutdown")
    public ManagedChannel agentRuntimeManagedChannel(ChatBffProperties properties) {
        ChatBffProperties.Grpc grpc = properties.getAgentRuntime().getGrpc();
        return ManagedChannelBuilder.forAddress(grpc.getHost(), grpc.getPort())
                .usePlaintext()
                .build();
    }
}

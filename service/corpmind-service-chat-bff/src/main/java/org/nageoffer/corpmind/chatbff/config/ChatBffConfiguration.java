package org.nageoffer.corpmind.chatbff.config;

import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Chat-BFF 基础设施 Bean：MyBatis-Plus 插件及下游 Agent、入库编排服务的 {@link WebClient}。
 */
@Configuration
@RequiredArgsConstructor
@EnableConfigurationProperties(ChatBffProperties.class)
public class ChatBffConfiguration {

    private final ChatBffProperties properties;

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        return new MybatisPlusInterceptor();
    }

    @Bean("agentRuntimeWebClient")
    public WebClient agentRuntimeWebClient() {
        return WebClient.builder()
                .baseUrl(properties.getAgentRuntime().getBaseUrl())
                .build();
    }

    @Bean("ingestionOrchWebClient")
    public WebClient ingestionOrchWebClient() {
        return WebClient.builder()
                .baseUrl(properties.getIngestionOrch().getBaseUrl())
                .build();
    }
}

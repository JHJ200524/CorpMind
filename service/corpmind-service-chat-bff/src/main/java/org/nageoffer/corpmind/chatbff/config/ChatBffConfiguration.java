package org.nageoffer.corpmind.chatbff.config;

import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Chat-BFF Spring 配置：注册 MyBatis-Plus 与下游 HTTP 客户端。
 * <p>属性来源 {@link ChatBffProperties}，绑定前缀 {@code corpmind.chat-bff}。
 */
@Configuration
@RequiredArgsConstructor
@EnableConfigurationProperties(ChatBffProperties.class)
public class ChatBffConfiguration {

    /** 下游 baseUrl 等，由 application.yml / 环境变量注入。 */
    private final ChatBffProperties properties;

    /**
     * MyBatis-Plus 拦截器链入口。
     * <p>后续可追加：多租户 {@code TenantLineInnerInterceptor}、分页 {@code PaginationInnerInterceptor} 等。
     */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        // 当前无 InnerInterceptor；接入租户/分页时在此 add
        return new MybatisPlusInterceptor();
    }

    /**
     * 调用 Python Agent-Runtime 的 WebClient（流式对话、工具调用等）。
     * <p>Bean 名称 {@code agentRuntimeWebClient}，供 {@code @Qualifier} 注入。
     */
    @Bean("agentRuntimeWebClient")
    public WebClient agentRuntimeWebClient() {
        // 从配置读取 Agent 服务根地址
        String baseUrl = properties.getAgentRuntime().getBaseUrl();
        // 构建相对路径可拼接的 WebClient
        return WebClient.builder()
                .baseUrl(baseUrl)
                .build();
    }

    /**
     * 调用 Ingestion-Orch 的 WebClient（知识库变更、文档任务回调等）。
     * <p>Bean 名称 {@code ingestionOrchWebClient}。
     */
    @Bean("ingestionOrchWebClient")
    public WebClient ingestionOrchWebClient() {
        // 从配置读取入库编排服务根地址
        String baseUrl = properties.getIngestionOrch().getBaseUrl();
        return WebClient.builder()
                .baseUrl(baseUrl)
                .build();
    }
}

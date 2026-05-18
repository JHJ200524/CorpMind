package org.nageoffer.corpmind.chatbff;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * Chat-BFF 微服务启动入口。
 * <p>
 * 对前端暴露会话、知识库、对话流（SSE）、反馈等 API；
 * 编排调用 Agent-Runtime（流式对话）与 Ingestion-Orch（知识库变更通知）。
 * </p>
 */
@SpringBootApplication
@EnableFeignClients
@MapperScan("org.nageoffer.corpmind.chatbff.infrastructure.persistence.mapper")
public class CorpMindChatBffApplication {

    /**
     * <p><b>方法职责：</b>启动 Chat-BFF（WebFlux + MyBatis + Feign + gRPC 客户端）。</p>
     * <p><b>执行链路：</b>Spring Boot 扫描 → 注册 Mapper → 监听 HTTP。</p>
     * <p><b>异常兜底：</b>启动失败进程退出。</p>
     * <p><b>返回含义：</b>void。</p>
     */
    public static void main(String[] args) {
        SpringApplication.run(CorpMindChatBffApplication.class, args);
    }
}

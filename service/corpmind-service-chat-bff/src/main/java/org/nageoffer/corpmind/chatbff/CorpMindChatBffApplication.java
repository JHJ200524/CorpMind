package org.nageoffer.corpmind.chatbff;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Chat-BFF 微服务启动入口。
 * <p>
 * 对前端暴露会话、知识库、对话流（SSE）、反馈等 API；
 * 编排调用 Agent-Runtime（流式对话）与 Ingestion-Orch（知识库变更通知）。
 * </p>
 */
@SpringBootApplication
@MapperScan("org.nageoffer.corpmind.chatbff.dal.mapper")
public class CorpMindChatBffApplication {

    /**
     * JVM 入口：启动 Spring Boot 并扫描 MyBatis Mapper。
     *
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        // @SpringBootApplication 扫描 org.nageoffer.corpmind.chatbff 及子包
        // @MapperScan 注册 dal.mapper 下 MyBatis 接口（实体表就绪后生效）
        SpringApplication.run(CorpMindChatBffApplication.class, args);
    }
}

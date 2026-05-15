package org.nageoffer.corpmind.chatbff;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Chat-BFF 启动类：对前端暴露会话、知识库、对话流（SSE）等 API，并编排调用 Agent-Runtime、Ingestion-Orch。
 */
@SpringBootApplication
@MapperScan("org.nageoffer.corpmind.chatbff.dal.mapper")
public class CorpMindChatBffApplication {

    public static void main(String[] args) {
        SpringApplication.run(CorpMindChatBffApplication.class, args);
    }
}

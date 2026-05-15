package org.nageoffer.corpmind.ingestionorch;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Ingestion-Orch 微服务启动入口。
 * <p>
 * 职责：接收文档上传与入库任务创建请求，将任务编排消息投递到 Redis Stream（或后续 MQ），
 * 由下游解析/切片/向量化 Worker 异步消费。
 * </p>
 */
@SpringBootApplication
@MapperScan("org.nageoffer.corpmind.ingestionorch.dal.mapper")
public class CorpMindIngestionOrchApplication {

    /**
     * JVM 入口：启动 Spring Boot 容器并注册 MyBatis Mapper 扫描。
     *
     * @param args 命令行参数（如 {@code --spring.profiles.active=dev}）
     */
    public static void main(String[] args) {
        // 以当前类为配置源启动嵌入式 Tomcat 与全部 @Configuration Bean
        SpringApplication.run(CorpMindIngestionOrchApplication.class, args);
    }
}

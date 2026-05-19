package org.nageoffer.corpmind.ingestionorch;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 入库编排（Ingestion-Orch）微服务启动入口。
 * <p>受理文档上传与任务创建，向 Redis Stream 等通道投递消息，由 Ingestion-Worker 异步完成解析与索引。</p>
 */
@SpringBootApplication
@MapperScan("org.nageoffer.corpmind.ingestionorch.infrastructure.persistence.mapper")
public class CorpMindIngestionOrchApplication {

    /**
     * JVM 入口：启动 Spring Boot 容器并注册 MyBatis Mapper 扫描。
     *
     * @param args 命令行参数（如 {@code --spring.profiles.active=dev}）
     */
    public static void main(String[] args) {
        SpringApplication.run(CorpMindIngestionOrchApplication.class, args);
    }
}

package org.nageoffer.corpmind.ingestionorch;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Ingestion-Orch 启动类：接收上传与入库任务编排，向 Redis Stream 等投递异步解析任务。
 */
@SpringBootApplication
@MapperScan("org.nageoffer.corpmind.ingestionorch.dal.mapper")
public class CorpMindIngestionOrchApplication {

    public static void main(String[] args) {
        SpringApplication.run(CorpMindIngestionOrchApplication.class, args);
    }
}

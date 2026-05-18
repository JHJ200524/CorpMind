package org.nageoffer.corpmind.ingestionorch;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Ingestion-Orch 应用上下文冒烟测试。
 * <p>
 * 使用内存 H2 与默认 Redis 主机占位，验证 Spring 容器能正常启动。
 * </p>
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:orch;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.data.redis.host=localhost",
        "spring.data.redis.port=6379",
        "spring.cloud.nacos.discovery.enabled=false",
        "spring.cloud.nacos.config.enabled=false"
})
class CorpMindIngestionOrchApplicationTests {

    /**
     * 无断言：仅确认 Bean 定义与自动配置无循环依赖或缺失依赖。
     */
    @Test
    void contextLoads() {
        // 测试方法体 intentionally empty
    }
}

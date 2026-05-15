package org.nageoffer.corpmind.ingestionorch;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Ingestion-Orch 应用上下文测试：内存 H2 + 默认 Redis 主机占位。
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:orch;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.data.redis.host=localhost",
        "spring.data.redis.port=6379"
})
class CorpMindIngestionOrchApplicationTests {

    @Test
    void contextLoads() {
    }
}

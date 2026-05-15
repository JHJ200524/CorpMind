package org.nageoffer.corpmind.chatbff;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Chat-BFF 应用上下文测试：使用内存 H2 模拟 PostgreSQL，避免依赖真实数据库。
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:chatbff;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.data.redis.host=localhost",
        "spring.data.redis.port=6379"
})
class CorpMindChatBffApplicationTests {

    @Test
    void contextLoads() {
    }
}

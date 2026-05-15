package org.nageoffer.corpmind.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/** 网关 Spring 上下文加载冒烟测试。 */
@SpringBootTest
class CorpMindGatewayApplicationTests {

    /**
     * 验证网关应用上下文能正常装配（依赖、配置 Bean 无循环或缺失）。
     */
    @Test
    void contextLoads() {
    }
}

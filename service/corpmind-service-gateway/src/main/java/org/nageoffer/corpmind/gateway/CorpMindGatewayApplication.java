package org.nageoffer.corpmind.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * CorpMind 边缘网关启动类：统一入口路由、安全与跨域，转发至 Chat-BFF、Ingestion-Orch 等下游服务。
 */
@SpringBootApplication
public class CorpMindGatewayApplication {

    /**
     * 启动 Spring Boot 应用，加载网关自动配置、路由与安全组件。
     *
     * @param args 命令行参数（如 {@code --server.port} 等）
     */
    public static void main(String[] args) {
        SpringApplication.run(CorpMindGatewayApplication.class, args);
    }
}

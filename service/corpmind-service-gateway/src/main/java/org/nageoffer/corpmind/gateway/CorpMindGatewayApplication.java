package org.nageoffer.corpmind.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * CorpMind 边缘网关启动类：统一入口路由、安全与跨域，转发至 Chat-BFF、Ingestion-Orch 等下游服务。
 */
@SpringBootApplication
public class CorpMindGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(CorpMindGatewayApplication.class, args);
    }
}

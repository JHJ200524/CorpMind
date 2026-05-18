package org.nageoffer.corpmind.gateway;

import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * CorpMind API 网关微服务启动入口。
 * <p>
 * 统一承接北向 HTTP 流量，负责路由转发、认证鉴权、灰度选路、限流与对话并发控制；
 * 下游通过 {@code lb://} 与 Nacos 发现对接 Auth、Chat-BFF、Ingestion-Orch 等服务。
 * </p>
 *
 * @see org.nageoffer.corpmind.gateway.bootstrap.config.GatewayBootstrapConfiguration
 */
@SpringBootApplication
public class GatewayApplication {

    /**
     * <p><b>方法职责：</b>启动网关进程并加载自动配置、过滤器链与 RouteLocator。</p>
     * <p><b>执行链路：</b>Spring Boot 扫描 → Nacos/Redis/Security Bean 初始化 → Netty 监听 HTTP。</p>
     * <p><b>异常兜底：</b>启动失败进程退出；无运行时兜底逻辑。</p>
     * <p><b>返回含义：</b>void；成功时阻塞直至进程结束。</p>
     */
    public static void main(String[] args) {
        org.springframework.boot.SpringApplication.run(GatewayApplication.class, args);
    }
}

package org.nageoffer.corpmind.auth;

import org.mybatis.spring.annotation.MapperScan;
import org.nageoffer.corpmind.auth.config.AuthServiceProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * 认证授权微服务启动入口（HTTP REST + gRPC 内省）。
 * <p>
 * 提供密码登录、刷新令牌轮换、登出黑名单、访问令牌内省；数据按租户（domain）隔离。
 * </p>
 */
@SpringBootApplication
@MapperScan("org.nageoffer.corpmind.auth.infrastructure.persistence.mapper")
@EnableConfigurationProperties(AuthServiceProperties.class)
public class CorpMindAuthApplication {

    /**
     * <p><b>方法职责：</b>启动 Auth 进程，加载持久化、JWT、Redis 黑名单与 gRPC 服务。</p>
     * <p><b>执行链路：</b>Spring Boot 扫描 → MyBatis Mapper → {@link org.nageoffer.corpmind.auth.infrastructure.grpc.GrpcServerLifecycle} 监听 gRPC 端口。</p>
     * <p><b>异常兜底：</b>启动失败进程退出。</p>
     * <p><b>返回含义：</b>void。</p>
     */
    public static void main(String[] args) {
        SpringApplication.run(CorpMindAuthApplication.class, args);
    }
}

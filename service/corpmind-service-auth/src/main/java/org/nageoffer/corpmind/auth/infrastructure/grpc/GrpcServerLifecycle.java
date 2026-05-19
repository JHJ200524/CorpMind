package org.nageoffer.corpmind.auth.infrastructure.grpc;

import io.grpc.Server;
import io.grpc.netty.shaded.io.grpc.netty.NettyServerBuilder;
import java.io.IOException;
import java.util.concurrent.TimeUnit;
import org.nageoffer.corpmind.auth.config.AuthServiceProperties;
import org.nageoffer.corpmind.auth.interfaces.grpc.AuthGrpcService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

/**
 * Auth gRPC 服务生命周期：与 Spring 容器同启停。
 */
@Component
public class GrpcServerLifecycle implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(GrpcServerLifecycle.class);

    private final AuthServiceProperties properties;
    private final AuthGrpcService authGrpcService;
    private volatile boolean running;
    private Server server;

    public GrpcServerLifecycle(AuthServiceProperties properties,
                               AuthGrpcService authGrpcService) {
        this.properties = properties;
        this.authGrpcService = authGrpcService;
    }

    /**
     * <p><b>方法职责：</b>绑定端口并启动 gRPC Server。</p>
     * <p><b>异常兜底：</b>IO 失败 → {@link IllegalStateException} 导致应用启动失败。</p>
     * <p><b>返回含义：</b>void。</p>
     */
    @Override
    public void start() {
        if (running) {
            return;
        }
        try {
            server = NettyServerBuilder.forPort(properties.getGrpc().getPort())
                    .addService(authGrpcService)
                    .build()
                    .start();
            running = true;
            log.info("Auth gRPC server started on port {}", properties.getGrpc().getPort());
        } catch (IOException exception) {
            throw new IllegalStateException("failed to start auth gRPC server", exception);
        }
    }

    /**
     * <p><b>方法职责：</b>优雅关闭 gRPC（最多等待 5s）。</p>
     * <p><b>异常兜底：</b>中断时恢复线程 interrupt 状态。</p>
     */
    @Override
    public void stop() {
        if (server != null) {
            server.shutdown();
            try {
                server.awaitTermination(5, TimeUnit.SECONDS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
        }
        running = false;
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public int getPhase() {
        return Integer.MAX_VALUE;
    }

    @Override
    public boolean isAutoStartup() {
        return true;
    }
}

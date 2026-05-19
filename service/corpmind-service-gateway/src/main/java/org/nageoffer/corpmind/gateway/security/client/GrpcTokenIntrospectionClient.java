package org.nageoffer.corpmind.gateway.security.client;



import io.grpc.ManagedChannel;

import io.grpc.ManagedChannelBuilder;

import java.util.concurrent.TimeUnit;

import lombok.RequiredArgsConstructor;

import org.nageoffer.corpmind.gateway.security.model.AccessTokenPrincipal;

import org.nageoffer.corpmind.proto.rag.v1.AuthServiceGrpc;

import org.nageoffer.corpmind.proto.rag.v1.IntrospectAccessTokenRequest;

import org.nageoffer.corpmind.proto.rag.v1.IntrospectAccessTokenResponse;

import org.springframework.stereotype.Component;

import reactor.core.publisher.Mono;

import reactor.core.scheduler.Schedulers;



/**
 * 基于 gRPC 的 Token 内省客户端
 * 用于校验 accessToken 并解析用户信息
 */
@Component
@RequiredArgsConstructor
public class GrpcTokenIntrospectionClient implements TokenIntrospectionClient {

    /** gRPC 目标地址解析器（从注册中心或配置获取 Auth 服务地址） */
    private final AuthGrpcTargetResolver targetResolver;

    /**
     * 对外提供响应式内省入口
     *
     * - 包装同步 gRPC 调用为 Mono
     * - 放到 boundedElastic 线程池，避免阻塞 Reactor 线程
     */
    @Override
    public Mono<AccessTokenPrincipal> introspect(String accessToken) {
        return Mono.fromCallable(() -> doIntrospect(accessToken))
                .subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 同步调用 Auth 服务进行 Token 校验
     *
     * 流程：
     * 1. 解析 Auth 服务地址
     * 2. 建立 gRPC 连接
     * 3. 调用 introspect 接口（3秒超时）
     * 4. 校验 token 是否有效
     * 5. 转换为 AccessTokenPrincipal
     *
     * 异常：
     * - token 无效 → IllegalStateException
     * - 网络/超时 → 直接抛出
     */
    private AccessTokenPrincipal doIntrospect(String accessToken) throws InterruptedException {

        // 1. 获取 Auth 服务地址
        AuthGrpcTargetResolver.GrpcTarget target = targetResolver.resolve();

        // 2. 创建 gRPC 连接
        ManagedChannel channel = ManagedChannelBuilder
                .forAddress(target.host(), target.port())
                .usePlaintext()
                .build();

        try {
            // 3. 调用 gRPC 接口（带超时）
            IntrospectAccessTokenResponse response =
                    AuthServiceGrpc.newBlockingStub(channel)
                            .withDeadlineAfter(3, TimeUnit.SECONDS)
                            .introspectAccessToken(
                                    IntrospectAccessTokenRequest.newBuilder()
                                            .setAccessToken(accessToken)
                                            .build()
                            );

            // 4. 校验 token 是否有效
            if (!response.getActive() || !response.hasPrincipal()) {
                throw new IllegalStateException(response.getErrorMessage());
            }

            // 5. 映射为领域对象
            return AccessTokenPrincipal.builder()
                    .userId(response.getPrincipal().getUserId())
                    .username(response.getPrincipal().getUsername())
                    .displayName(response.getPrincipal().getDisplayName())
                    .domainId(response.getPrincipal().getDomainId())
                    .deptId(response.getPrincipal().getDeptId())
                    .roleCodes(response.getPrincipal().getRolesList())
                    .tokenVersion(response.getPrincipal().getTokenVersion())
                    .jti(response.getPrincipal().getJti())
                    .build();

        } finally {
            // 6. 关闭连接（避免资源泄漏）
            channel.shutdownNow();
        }
    }
}
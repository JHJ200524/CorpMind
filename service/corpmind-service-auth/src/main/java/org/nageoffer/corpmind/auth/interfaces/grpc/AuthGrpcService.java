package org.nageoffer.corpmind.auth.interfaces.grpc;

import io.grpc.stub.StreamObserver;
import org.nageoffer.corpmind.auth.application.dto.IntrospectionResult;
import org.nageoffer.corpmind.auth.application.service.AuthApplicationService;
import org.nageoffer.corpmind.proto.rag.v1.AuthPrincipal;
import org.nageoffer.corpmind.proto.rag.v1.AuthServiceGrpc;
import org.nageoffer.corpmind.proto.rag.v1.IntrospectAccessTokenRequest;
import org.nageoffer.corpmind.proto.rag.v1.IntrospectAccessTokenResponse;
import org.springframework.stereotype.Component;

/**
 * Auth gRPC 服务：供 API 网关同步内省访问令牌。
 */
@Component
public class AuthGrpcService extends AuthServiceGrpc.AuthServiceImplBase {

    private final AuthApplicationService authApplicationService;

    public AuthGrpcService(AuthApplicationService authApplicationService) {
        this.authApplicationService = authApplicationService;
    }

    /**
     * <p><b>方法职责：</b>实现 {@code IntrospectAccessToken} RPC，将应用层内省结果映射为 protobuf。</p>
     * <p><b>执行链路：</b>取 accessToken → {@link AuthApplicationService#introspect} → 填充 active/principal/error → onNext/onCompleted。</p>
     * <p><b>异常兜底：</b>应用层已吞 {@link org.nageoffer.corpmind.convention.exception.ClientException}；未预期异常由 gRPC 框架转为 INTERNAL。</p>
     * <p><b>返回含义：</b>通过 {@code responseObserver} 推送单条 {@link IntrospectAccessTokenResponse} 后完成流。</p>
     */
    @Override
    public void introspectAccessToken(IntrospectAccessTokenRequest request,
                                      StreamObserver<IntrospectAccessTokenResponse> responseObserver) {
        IntrospectionResult result = authApplicationService.introspect(request.getAccessToken());
        IntrospectAccessTokenResponse.Builder builder = IntrospectAccessTokenResponse.newBuilder()
                .setActive(result.isActive())
                .setErrorCode(result.getErrorCode() == null ? "" : result.getErrorCode())
                .setErrorMessage(result.getErrorMessage() == null ? "" : result.getErrorMessage());
        if (result.isActive() && result.getPrincipal() != null) {
            builder.setPrincipal(AuthPrincipal.newBuilder()
                    .setUserId(result.getPrincipal().getUserId())
                    .setUsername(result.getPrincipal().getUsername())
                    .setDisplayName(nullToEmpty(result.getPrincipal().getDisplayName()))
                    .setDomainId(result.getPrincipal().getDomainId())
                    .setDeptId(nullToEmpty(result.getPrincipal().getDeptId()))
                    .addAllRoles(result.getPrincipal().getRoleCodes())
                    .setTokenVersion(result.getPrincipal().getTokenVersion())
                    .setJti(result.getPrincipal().getJti())
                    .build());
        }
        responseObserver.onNext(builder.build());
        responseObserver.onCompleted();
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}

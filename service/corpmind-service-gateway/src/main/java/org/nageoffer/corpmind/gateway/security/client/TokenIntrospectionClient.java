package org.nageoffer.corpmind.gateway.security.client;

import org.nageoffer.corpmind.gateway.security.model.AccessTokenPrincipal;
import reactor.core.publisher.Mono;

/**
 * 访问令牌内省端口（防腐层）。
 */
public interface TokenIntrospectionClient {

    /**
     * <p><b>方法职责：</b>将不透明访问令牌解析为可信用户主体。</p>
     * <p><b>执行链路：</b>由实现类（如 {@link GrpcTokenIntrospectionClient}）调用 Auth 内省 RPC。</p>
     * <p><b>异常兜底：</b>实现类以 {@code Mono.error} 表示失败；调用方负责统一 HTTP 语义。</p>
     * <p><b>返回含义：</b>成功发射 {@link AccessTokenPrincipal}；无效令牌不发射 onNext。</p>
     *
     * @param accessToken Bearer 后的原始令牌
     */
    Mono<AccessTokenPrincipal> introspect(String accessToken);
}

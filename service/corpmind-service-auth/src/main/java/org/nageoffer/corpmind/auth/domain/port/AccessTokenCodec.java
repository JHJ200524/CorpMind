package org.nageoffer.corpmind.auth.domain.port;

import org.nageoffer.corpmind.auth.domain.model.AccessTokenClaims;

/**
 * 访问令牌编解码端口（JWT 等实现可替换）。
 */
public interface AccessTokenCodec {

    /**
     * <p><b>方法职责：</b>签发 signed access token。</p>
     * <p><b>返回含义：</b>compact token 字符串。</p>
     */
    String issue(AccessTokenClaims claims);

    /**
     * <p><b>方法职责：</b>验签并解析 token。</p>
     * <p><b>异常兜底：</b>由实现映射为 {@link org.nageoffer.corpmind.convention.exception.ClientException}。</p>
     * <p><b>返回含义：</b>{@link AccessTokenClaims}。</p>
     */
    AccessTokenClaims parse(String token);
}

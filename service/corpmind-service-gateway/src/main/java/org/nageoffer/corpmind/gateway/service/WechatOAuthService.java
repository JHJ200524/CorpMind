package org.nageoffer.corpmind.gateway.service;

import org.nageoffer.corpmind.gateway.model.OAuthIdentity;
import reactor.core.publisher.Mono;

/**
 * 微信网页授权：用一次性 {@code code} 换取用户 openid/unionid 等身份标识。
 */
public interface WechatOAuthService {

    /**
     * 调用微信接口将授权码换为 {@link OAuthIdentity}；code 仅能使用一次。
     *
     * @param code 微信回调所带授权码
     * @return 异步身份结果；失败时 Mono 以错误终止
     */
    Mono<OAuthIdentity> exchangeCode(String code);
}

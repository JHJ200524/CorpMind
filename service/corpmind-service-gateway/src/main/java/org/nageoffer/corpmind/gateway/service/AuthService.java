package org.nageoffer.corpmind.gateway.service;

import org.nageoffer.corpmind.gateway.model.AuthTokens;
import org.nageoffer.corpmind.gateway.model.GatewayUserPrincipal;
import org.nageoffer.corpmind.gateway.model.request.AuthLoginRequest;
import org.nageoffer.corpmind.gateway.model.request.AuthLogoutRequest;
import org.nageoffer.corpmind.gateway.model.request.AuthRefreshRequest;
import org.nageoffer.corpmind.gateway.model.response.WechatAuthorizeUrlResponse;
import reactor.core.publisher.Mono;

/**
 * 网关认证能力：账号登录、刷新、登出、微信 OAuth 授权链接，以及访问令牌到用户主体的解析。
 */
public interface AuthService {

    /**
     * 使用用户名密码（或同类凭证）执行登录，签发访问令牌与刷新令牌。
     *
     * @param request 登录请求体（账号、密码、设备指纹等）
     * @return 异步返回签发成功的 {@link AuthTokens}
     */
    Mono<AuthTokens> login(AuthLoginRequest request);

    /**
     * 使用刷新令牌换取新的访问令牌（及可能轮换的刷新令牌）。
     *
     * @param request 刷新请求体，含刷新令牌等字段
     * @return 异步返回新的 {@link AuthTokens}
     */
    Mono<AuthTokens> refresh(AuthRefreshRequest request);

    /**
     * 登出当前会话：作废服务端记录的刷新令牌等状态（具体策略由实现决定）。
     *
     * @param currentAccessToken 当前请求携带的访问令牌，用于定位会话
     * @param request            登出请求体（如设备信息）
     * @return 异步空完成信号
     */
    Mono<Void> logout(String currentAccessToken, AuthLogoutRequest request);

    /**
     * 构造微信网页授权跳转 URL（含 state 等防 CSRF 参数，由实现组装）。
     *
     * @param redirectUri OAuth 回调地址，需与微信开放平台配置一致
     * @param clientId    前端或业务方传入的客户端标识（用于区分应用）
     * @param deviceHash  设备指纹哈希，用于绑定 state 与防重放
     * @return 异步返回授权页 URL 等响应数据
     */
    Mono<WechatAuthorizeUrlResponse> buildWechatAuthorizeUrl(String redirectUri, String clientId, String deviceHash);

    /**
     * 解析访问令牌字符串为网关用户主体（验签、过期检查、声明映射）；非法令牌由实现抛出业务异常。
     *
     * @param accessToken JWT 或网关约定的访问令牌原文（不含 {@code Bearer} 前缀）
     * @return 非空 {@link GatewayUserPrincipal}
     */
    GatewayUserPrincipal parseCurrentUser(String accessToken);
}

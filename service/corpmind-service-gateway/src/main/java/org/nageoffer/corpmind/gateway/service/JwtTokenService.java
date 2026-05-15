package org.nageoffer.corpmind.gateway.service;

import org.nageoffer.corpmind.gateway.model.GatewayUserPrincipal;

/**
 * 网关 JWT：访问令牌签发与解析、存活时间查询，以及 OAuth state 专用 JWT。
 */
public interface JwtTokenService {

    /**
     * 签发访问令牌（AT），写入用户、租户、角色、令牌版本等声明。
     *
     * @param principal 网关用户主体
     * @return 紧凑序列化 JWT 字符串
     */
    String generateAccessToken(GatewayUserPrincipal principal);

    /**
     * 验签并解析访问令牌为 {@link GatewayUserPrincipal}；非法或过期抛业务异常。
     *
     * @param token 访问令牌 JWT 原文
     * @return 解析后的用户主体
     */
    GatewayUserPrincipal parseAccessToken(String token);

    /**
     * @param token 访问令牌 JWT 原文
     * @return 距离过期至少 1 秒的剩余存活秒数
     */
    long getRemainingLifetimeSeconds(String token);

    /**
     * 签发仅用于 OAuth state 的短期 JWT（受众与访问令牌区分）。
     *
     * @param redirectUri OAuth 回调地址
     * @param clientId    客户端标识
     * @param deviceHash  设备指纹
     * @return state JWT 字符串
     */
    String generateStateToken(String redirectUri, String clientId, String deviceHash);

    /**
     * 解析 state JWT 载荷；受众或字段不完整时抛业务异常。
     *
     * @param token state JWT 原文
     * @return 结构化载荷
     */
    StatePayload parseStateToken(String token);

    /**
     * OAuth state JWT 解析后的载荷。
     *
     * @param stateId     对应 JWT {@code jti}，用于 Redis 等侧的一次性消费键
     * @param nonce       随机数，防重放
     * @param redirectUri 授权时绑定的回调地址
     * @param clientId    授权时绑定的客户端
     * @param deviceHash  授权时绑定的设备指纹，可为空串
     */
    record StatePayload(String stateId, String nonce, String redirectUri, String clientId, String deviceHash) {
    }
}

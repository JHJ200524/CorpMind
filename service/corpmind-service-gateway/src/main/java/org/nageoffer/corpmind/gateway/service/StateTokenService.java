package org.nageoffer.corpmind.gateway.service;

/**
 * 微信 OAuth 等场景下的 {@code state}：生成、服务端一次性消费校验，防止 CSRF 与重放。
 */
public interface StateTokenService {

    /**
     * 生成并登记待消费的 state（通常为内嵌签名的 JWT），返回给前端拼入授权 URL。
     *
     * @param redirectUri OAuth 回调地址，须与后续校验一致
     * @param clientId    客户端标识
     * @param deviceHash  设备指纹
     * @return 编码后的 state 字符串
     */
    String createState(String redirectUri, String clientId, String deviceHash);

    /**
     * 校验 state 签名与载荷，确认与当前 redirectUri/clientId/deviceHash 一致后原子消费；失败抛业务异常。
     *
     * @param state        授权回调带回的 state
     * @param redirectUri  本次登录使用的回调地址
     * @param clientId     客户端标识
     * @param deviceHash   设备指纹
     */
    void validateAndConsume(String state, String redirectUri, String clientId, String deviceHash);
}

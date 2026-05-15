package org.nageoffer.corpmind.gateway.service;

import org.nageoffer.corpmind.gateway.model.GatewayUserPrincipal;
import org.nageoffer.corpmind.gateway.model.RefreshTokenRecord;

/**
 * 刷新令牌家族生命周期：签发根令牌、按令牌查询、轮换、整族吊销，以及访问令牌 jti 黑名单。
 */
public interface RefreshTokenService {

    /**
     * 为登录成功用户签发刷新令牌链的「根」令牌，并绑定客户端与设备指纹。
     *
     * @param principal  当前用户主体（须含 userId、tokenVersion、access jti 等上下文）
     * @param clientId   客户端标识（如 web、mobile）
     * @param deviceHash 设备指纹哈希，用于与刷新令牌一并校验
     * @return 明文刷新令牌（由实现定义格式，通常为 tokenId.secret）
     */
    String issueRootToken(GatewayUserPrincipal principal, String clientId, String deviceHash);

    /**
     * 根据刷新令牌明文加载元数据并校验摘要；不存在或摘要不匹配时抛业务异常。
     *
     * @param refreshToken 客户端提交的刷新令牌原文
     * @return 非空的 {@link RefreshTokenRecord}
     */
    RefreshTokenRecord findByRefreshToken(String refreshToken);

    /**
     * 在校验旧刷新令牌有效且未重放的前提下，签发下一条刷新令牌并标记旧令已使用。
     *
     * @param refreshToken 当前持有的刷新令牌
     * @param clientId     必须与签发时记录的 clientId 一致
     * @param deviceHash   必须与签发时记录的 deviceHash 一致
     * @param principal    轮换后要绑定的新访问主体（用户版本等）
     * @return 新的明文刷新令牌
     */
    String rotateToken(String refreshToken, String clientId, String deviceHash, GatewayUserPrincipal principal);

    /**
     * 根据任意家族内刷新令牌吊销整个令牌家族（被盗用、登出、版本不一致等场景）。
     *
     * @param refreshToken 家族内任一枚刷新令牌；若无法解析则静默忽略
     * @param reason       吊销原因，便于审计或日志
     */
    void revokeFamilyByRefreshToken(String refreshToken, String reason);

    /**
     * 在剩余存活期内将访问令牌的 jti 记入黑名单，用于登出后即时失效访问令牌。
     *
     * @param jti         访问令牌唯一 id（JWT jti）
     * @param ttlSeconds  黑名单记录存活秒数，通常与 AT 剩余有效期一致
     */
    void blacklistAccessToken(String jti, long ttlSeconds);

    /**
     * @param jti 访问令牌 jti
     * @return {@code true} 表示已在黑名单中
     */
    boolean isBlacklisted(String jti);
}

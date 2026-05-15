package org.nageoffer.corpmind.gateway.service;

import java.util.Optional;
import org.nageoffer.corpmind.gateway.model.OAuthIdentity;
import org.nageoffer.corpmind.gateway.model.UserIdentity;

/**
 * 网关侧用户目录：白名单用户查询、OAuth 绑定解析、令牌版本读取与缓存。
 */
public interface UserIdentityService {

    /**
     * @param username 登录名
     * @return 启用中的用户；不存在或未启用则为 empty
     */
    Optional<UserIdentity> findByUsername(String username);

    /**
     * @param userId 用户主键
     * @return 启用中的用户；不存在或未启用则为 empty
     */
    Optional<UserIdentity> findByUserId(String userId);

    /**
     * 按第三方身份（如微信 openid/unionid）解析到内部白名单用户。
     *
     * @param identity 第三方身份载体，不可为 null
     * @return 匹配且启用中的用户；无绑定则为 empty
     */
    Optional<UserIdentity> findByOAuthIdentity(OAuthIdentity identity);

    /**
     * 解析当前应在 JWT 中使用的 tokenVersion：优先读缓存，否则回落到用户目录中的版本。
     *
     * @param userId 用户主键
     * @return 令牌版本号（正整数语义由业务定义）
     */
    long resolveTokenVersion(String userId);

    /**
     * 将用户当前令牌版本写入缓存，供签发/校验 JWT 时与 {@link #resolveTokenVersion} 一致。
     *
     * @param userIdentity 用户实体（须含 userId 与 tokenVersion）
     */
    void cacheTokenVersion(UserIdentity userIdentity);
}

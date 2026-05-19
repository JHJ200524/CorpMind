package org.nageoffer.corpmind.auth.domain.service;

import org.nageoffer.corpmind.auth.domain.error.AuthErrorCode;
import org.nageoffer.corpmind.auth.domain.model.AuthUser;
import org.nageoffer.corpmind.auth.domain.port.PasswordHasher;
import org.nageoffer.corpmind.convention.exception.ClientException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 密码登录领域服务：校验用户状态与密码匹配。
 */
@Component
public class PasswordLoginDomainService {

    private final PasswordHasher passwordHasher;

    public PasswordLoginDomainService(PasswordHasher passwordHasher) {
        this.passwordHasher = passwordHasher;
    }

    /**
     * <p><b>方法职责：</b>判定用户是否允许密码登录且密码正确。</p>
     * <p><b>执行链路：</b>非空 → 用户 ACTIVE + 凭证 ACTIVE → {@link PasswordHasher#matches}。</p>
     * <p><b>异常兜底：</b>统一 {@link ClientException}（INVALID_CREDENTIALS / USER_DISABLED），不区分用户名与密码错误细节。</p>
     * <p><b>返回含义：</b>void；通过即继续签发令牌。</p>
     */
    public void verify(AuthUser authUser, String rawPassword) {
        if (authUser == null || !StringUtils.hasText(rawPassword)) {
            throw new ClientException(AuthErrorCode.INVALID_CREDENTIALS);
        }
        if (!authUser.isActive() || !authUser.hasActivePasswordCredential()) {
            throw new ClientException(AuthErrorCode.USER_DISABLED);
        }
        if (!StringUtils.hasText(authUser.getPasswordHash())
                || !passwordHasher.matches(rawPassword, authUser.getPasswordHash())) {
            throw new ClientException(AuthErrorCode.INVALID_CREDENTIALS);
        }
    }
}

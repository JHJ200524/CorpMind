package org.nageoffer.corpmind.auth.domain.service;

import java.time.Instant;
import org.nageoffer.corpmind.auth.domain.model.RefreshTokenSession;
import org.springframework.stereotype.Component;

/**
 * Refresh 令牌轮换领域规则：过期、重放、正常旋转。
 */
@Component
public class RefreshTokenDomainService {

    /**
     * <p><b>方法职责：</b>根据会话状态决定 refresh 请求应拒绝、吊销整族或允许轮换。</p>
     * <p><b>执行链路：</b>null/家族或 token 过期 → REJECT；已用/已吊销/非 ACTIVE → REVOKE_FAMILY（重放）；
     * 否则 ROTATE。</p>
     * <p><b>异常兜底：</b>无；由调用方将 Action 映射为业务异常。</p>
     * <p><b>返回含义：</b>{@link RefreshTokenDecision} 含 action 与可选 revokeReason。</p>
     */
    public RefreshTokenDecision evaluate(RefreshTokenSession session, Instant now) {
        if (session == null) {
            return new RefreshTokenDecision(RefreshTokenDecision.Action.REJECT, null);
        }
        if (session.isFamilyRevoked() || session.isFamilyExpired(now) || session.isExpired(now)) {
            return new RefreshTokenDecision(RefreshTokenDecision.Action.REJECT, null);
        }
        if (session.isUsed() || session.isRevoked() || !session.isActive()) {
            return new RefreshTokenDecision(RefreshTokenDecision.Action.REVOKE_FAMILY, "TOKEN_REPLAY_DETECTED");
        }
        return new RefreshTokenDecision(RefreshTokenDecision.Action.ROTATE, null);
    }
}

package org.nageoffer.corpmind.auth.domain.service;

/**
 * Refresh 轮换领域决策结果。
 *
 * @param action        后续应用服务应执行的动作
 * @param revokeReason  吊销家族时写入审计的原因码
 */
public record RefreshTokenDecision(Action action, String revokeReason) {

    /** Refresh 会话处置动作。 */
    public enum Action {
        /** 允许轮换并签发新令牌对。 */
        ROTATE,
        /** 检测到重放，吊销整个 refresh 家族。 */
        REVOKE_FAMILY,
        /** 拒绝请求（过期或无效）。 */
        REJECT
    }
}

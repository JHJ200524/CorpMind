package org.nageoffer.corpmind.chatbff.application.support;

import java.util.Set;
import org.nageoffer.corpmind.convention.exception.ClientException;
import org.nageoffer.corpmind.user.core.UserContext;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 从网关透传头解析的当前用户上下文（ThreadLocal / Reactor 由 user-starter 维护）。
 */
@Component
public class CurrentUser {

    /**
     * <p><b>方法职责：</b>获取当前用户 ID。</p>
     * <p><b>异常兜底：</b>缺失时 {@link ClientException}。</p>
     * <p><b>返回含义：</b>数值用户主键。</p>
     */
    public Long userId() {
        return parseRequired(UserContext.getUserId(), "Missing X-User-Id");
    }

    /**
     * <p><b>方法职责：</b>获取当前租户域 ID。</p>
     * <p><b>异常兜底：</b>缺失时 {@link ClientException}。</p>
     */
    public Long domainId() {
        return parseRequired(UserContext.getPrimaryDomainId(), "Missing X-Domain-Id");
    }

    /** @return 当前用户角色集合（可能为空集）。 */
    public Set<String> roles() {
        return UserContext.getRoles();
    }

    /** @return 请求 ID，可为 null。 */
    public String requestId() {
        return UserContext.getRequestId();
    }

    /** @return 是否系统管理员角色。 */
    public boolean isAdmin() {
        return roles().contains("SYSTEM_ADMIN");
    }

    private Long parseRequired(String value, String message) {
        if (!StringUtils.hasText(value)) {
            throw new ClientException(message);
        }
        return Long.parseLong(value);
    }
}

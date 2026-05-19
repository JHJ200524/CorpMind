package org.nageoffer.corpmind.data.support;

import org.nageoffer.corpmind.user.core.UserContext;
import org.springframework.util.StringUtils;

/**
 * 从 {@link org.nageoffer.corpmind.user.core.UserContext} 解析当前主域 ID 为 Long。
 */
public final class DomainSupport {

    private DomainSupport() {
    }

    /** 主域 ID；未登录或未配置域时返回 null。 */
    public static Long currentDomainIdOrNull() {
        String domainId = UserContext.getPrimaryDomainId();
        if (!StringUtils.hasText(domainId)) {
            return null;
        }
        return Long.parseLong(domainId);
    }
}

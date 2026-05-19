package org.nageoffer.corpmind.ingestionorch.application.support;

import org.nageoffer.corpmind.convention.exception.ClientException;
import org.nageoffer.corpmind.user.core.UserContext;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 从网关注入的 {@link UserContext} 读取当前用户与域，缺失时抛出客户端异常。
 * <p>与多租户数据隔离配合：所有查询、写入应以 {@link #domainId()} 为边界。</p>
 */
@Component
public class CurrentUser {

    /**
     * @return 当前用户 ID（由可信 Header 解析）
     * @throws ClientException 上下文中未携带用户 ID
     */
    public Long userId() {
        return parseRequired(UserContext.getUserId(), "Missing X-User-Id");
    }

    /**
     * @return 当前主域 ID，用于与表字段 {@code domain_id} 对齐
     * @throws ClientException 上下文中未携带域 ID
     */
    public Long domainId() {
        return parseRequired(UserContext.getPrimaryDomainId(), "Missing X-Domain-Id");
    }

    /** 非空且可解析为 {@link Long} 时返回，否则抛出 {@link ClientException}。 */
    private Long parseRequired(String value, String message) {
        if (!StringUtils.hasText(value)) {
            throw new ClientException(message);
        }
        return Long.parseLong(value);
    }
}

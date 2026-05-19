package org.nageoffer.corpmind.observability;

import java.util.UUID;
import org.nageoffer.corpmind.user.core.UserContext;
import org.slf4j.MDC;
import org.springframework.util.StringUtils;

/**
 * 统一读取当前请求的 requestId、domainId、userId、route（UserContext → Holder → MDC）。
 */
public final class CurrentRequestMetadata {

    private CurrentRequestMetadata() {
    }

    /** 请求 ID；依次尝试 UserContext、Holder、MDC，最后生成 UUID。 */
    public static String requestId() {
        String fromUserContext = UserContext.getRequestId();
        if (StringUtils.hasText(fromUserContext)) {
            return fromUserContext;
        }
        RequestMetadataSnapshot snapshot = RequestMetadataHolder.get();
        if (snapshot != null && StringUtils.hasText(snapshot.requestId())) {
            return snapshot.requestId();
        }
        String fromMdc = MDC.get(TraceConstants.MDC_TRACE_ID);
        return StringUtils.hasText(fromMdc) ? fromMdc : UUID.randomUUID().toString();
    }

    /** 主域 ID。 */
    public static String domainId() {
        String domainId = UserContext.getPrimaryDomainId();
        if (StringUtils.hasText(domainId)) {
            return domainId;
        }
        RequestMetadataSnapshot snapshot = RequestMetadataHolder.get();
        return snapshot == null ? null : snapshot.domainId();
    }

    /** 用户 ID。 */
    public static String userId() {
        String userId = UserContext.getUserId();
        if (StringUtils.hasText(userId)) {
            return userId;
        }
        RequestMetadataSnapshot snapshot = RequestMetadataHolder.get();
        return snapshot == null ? null : snapshot.userId();
    }

    /** 当前路由路径。 */
    public static String route() {
        RequestMetadataSnapshot snapshot = RequestMetadataHolder.get();
        return snapshot == null ? null : snapshot.route();
    }
}

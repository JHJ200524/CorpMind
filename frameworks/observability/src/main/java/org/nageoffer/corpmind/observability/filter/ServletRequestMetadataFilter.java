package org.nageoffer.corpmind.observability.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.nageoffer.corpmind.observability.RequestMetadataHolder;
import org.nageoffer.corpmind.observability.RequestMetadataSnapshot;
import org.nageoffer.corpmind.observability.TraceConstants;
import org.nageoffer.corpmind.user.core.UserConstant;
import org.slf4j.MDC;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Servlet 过滤器：生成/透传 requestId，写入 {@link RequestMetadataHolder} 与 MDC。
 */
public class ServletRequestMetadataFilter extends OncePerRequestFilter {

    /** {@inheritDoc} */
    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String requestId = headerOrDefault(request.getHeader(TraceConstants.HEADER_X_REQUEST_ID), UUID.randomUUID().toString());
        RequestMetadataSnapshot snapshot = new RequestMetadataSnapshot(
                requestId,
                request.getHeader(UserConstant.HEADER_X_DOMAIN_ID),
                request.getHeader(UserConstant.HEADER_X_USER_ID),
                request.getServletPath(),
                request.getRequestURI()
        );
        response.setHeader(TraceConstants.HEADER_X_REQUEST_ID, requestId);
        bind(snapshot);
        try {
            filterChain.doFilter(request, response);
        } finally {
            clear();
        }
    }

    /** 绑定 Holder 与 MDC。 */
    private void bind(RequestMetadataSnapshot snapshot) {
        RequestMetadataHolder.set(snapshot);
        MDC.put(TraceConstants.MDC_TRACE_ID, snapshot.requestId());
        putIfPresent(TraceConstants.MDC_DOMAIN_ID, snapshot.domainId());
        putIfPresent(TraceConstants.MDC_USER_ID, snapshot.userId());
        putIfPresent(TraceConstants.MDC_SERVICE, snapshot.service());
        putIfPresent(TraceConstants.MDC_ROUTE, snapshot.route());
    }

    /** 请求结束清理线程状态。 */
    private void clear() {
        RequestMetadataHolder.clear();
        MDC.remove(TraceConstants.MDC_TRACE_ID);
        MDC.remove(TraceConstants.MDC_DOMAIN_ID);
        MDC.remove(TraceConstants.MDC_USER_ID);
        MDC.remove(TraceConstants.MDC_SERVICE);
        MDC.remove(TraceConstants.MDC_ROUTE);
    }

    private void putIfPresent(String key, String value) {
        if (StringUtils.hasText(value)) {
            MDC.put(key, value);
        }
    }

    private String headerOrDefault(String value, String fallback) {
        return StringUtils.hasText(value) ? value : fallback;
    }
}

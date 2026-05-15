package org.nageoffer.corpmind.user.filter;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;

import org.nageoffer.corpmind.user.core.UserConstant;
import org.nageoffer.corpmind.user.core.UserContext;
import org.nageoffer.corpmind.user.core.UserInfoDTO;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

// Deleted:import static org.springframework.boot.autoconfigure.web.servlet.WebMvcProperties.MatchingStrategy.ANT_PATH_MATCHER;

/**
 * 用户信息传输过滤器
 */
public class UserTransmitFilter implements Filter {
    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    private static final Set<String> EXCLUDE_URLS = new HashSet<>(Arrays.asList(
            "/actuator/**",          // 健康检查（通配符）
            "/doc.html",             // Knife4j文档
            "/webjars/**",           // 静态资源
            "/v3/api-docs/**"        // OpenAPI接口文档

    ));

    @Override
    public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse, FilterChain filterChain) throws IOException, ServletException {

        HttpServletRequest httpServletRequest = (HttpServletRequest) servletRequest;
        String requestUri = httpServletRequest.getRequestURI();
        if (isExcludeUrl(requestUri)) {
            filterChain.doFilter(servletRequest, servletResponse);
            return;
        }

        String userId = httpServletRequest.getHeader(UserConstant.HEADER_X_USER_ID);
        if (StringUtils.hasText(userId)) {
            String role = httpServletRequest.getHeader(UserConstant.HEADER_X_ROLES);
            String domainId = httpServletRequest.getHeader(UserConstant.HEADER_X_DOMAIN_ID);
            String departmentId = httpServletRequest.getHeader(UserConstant.HEADER_X_DEPT_ID);


            UserInfoDTO userInfoDTO = UserInfoDTO.builder()
                    .userId(userId)
                    .role(role)
                    .departmentId(departmentId)
                    .build();
            UserContext.setUser(userInfoDTO);
        }
        try {
            filterChain.doFilter(servletRequest, servletResponse);
        } finally {
            UserContext.removeUser();
        }
    }

    private Set<String> parseCommaSeparated(String value) {
        if (!StringUtils.hasText(value)) {
            return Collections.emptySet();
        }
        String[] parts = value.split(",");
        Set<String> result = new HashSet<>(parts.length);
        for (String part : parts) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                result.add(trimmed);
            }
        }
        return Collections.unmodifiableSet(result);
    }

    private boolean isExcludeUrl(String requestUri) {
        for (String excludeUrl : EXCLUDE_URLS) {
            if (PATH_MATCHER.match(excludeUrl, requestUri)) {
                return true;
            }
        }
        return false;
    }
}

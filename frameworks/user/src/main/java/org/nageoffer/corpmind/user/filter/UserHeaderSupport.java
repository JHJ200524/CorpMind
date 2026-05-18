package org.nageoffer.corpmind.user.filter;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.nageoffer.corpmind.user.core.UserInfoDTO;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;

/**
 * 网关身份头校验、白名单路径与 {@link UserInfoDTO} 构建（包内可见）。
 */
final class UserHeaderSupport {

    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    private static final Set<String> EXCLUDE_URLS = new HashSet<>(Arrays.asList(
            "/actuator/health",
            "/actuator/info",
            "/api/v1/auth/login",
            "/api/v1/auth/login",
            "/api/v1/auth/refresh",
            "/api/v1/auth/oauth/wechat/authorize-url",
            "/api/v1/auth/oauth/wechat/callback"
    ));

    private UserHeaderSupport() {
    }

    /** 是否为无需身份头的路径（Actuator、Swagger 等）。 */
    static boolean isExcludeUrl(String requestUri) {
        for (String excludeUrl : EXCLUDE_URLS) {
            if (PATH_MATCHER.match(excludeUrl, requestUri)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 校验各头格式并组装 DTO；任一必填项非法时返回 null。
     */
    static UserInfoDTO validateAndBuild(String userId,
                                        String roleCodes,
                                        String domainId,
                                        String departmentId,
                                        String requestId) {
        if (!isValidSimpleHeader(userId)
                || !isValidSimpleHeader(domainId)
                || !isValidSimpleHeader(departmentId)
                || !isValidSimpleHeader(requestId)
                || parseCommaSeparated(roleCodes).isEmpty()) {
            return null;
        }
        return UserInfoDTO.builder()
                .userId(userId)
                .role(roleCodes)
                .departmentId(departmentId)
                .domainId(domainId)
                .requestId(requestId)
                .build();
    }

    /** 解析逗号分隔头为去重集合。 */
    static Set<String> parseCommaSeparated(String value) {
        if (!StringUtils.hasText(value)) {
            return Set.of();
        }
        Set<String> results = new HashSet<>();
        for (String item : value.split(",")) {
            String trimmed = item.trim();
            if (isValidSimpleHeader(trimmed)) {
                results.add(trimmed);
            }
        }
        return results;
    }

    /** 简单头值白名单：字母数字及 {@code _-,.:}。 */
    static boolean isValidSimpleHeader(String value) {
        return StringUtils.hasText(value) && value.matches("[A-Za-z0-9:_\\-,.]+");
    }
}

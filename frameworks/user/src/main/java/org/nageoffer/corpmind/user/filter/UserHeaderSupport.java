package org.nageoffer.corpmind.user.filter;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.nageoffer.corpmind.user.core.UserInfoDTO;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;

final class UserHeaderSupport {

    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    private static final Set<String> EXCLUDE_URLS = new HashSet<>(Arrays.asList(
            "/actuator/**",
            "/doc.html",
            "/webjars/**",
            "/v3/api-docs/**"
    ));

    private UserHeaderSupport() {
    }

    static boolean isExcludeUrl(String requestUri) {
        for (String excludeUrl : EXCLUDE_URLS) {
            if (PATH_MATCHER.match(excludeUrl, requestUri)) {
                return true;
            }
        }
        return false;
    }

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

    static boolean isValidSimpleHeader(String value) {
        return StringUtils.hasText(value) && value.matches("[A-Za-z0-9:_\\-,.]+");
    }
}

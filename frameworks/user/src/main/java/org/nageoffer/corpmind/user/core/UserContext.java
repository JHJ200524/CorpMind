package org.nageoffer.corpmind.user.core;

import com.alibaba.ttl.TransmittableThreadLocal;
import java.util.Collections;
import java.util.Optional;
import java.util.Set;

public final class UserContext {

    private static final ThreadLocal<UserInfoDTO> USER_THREAD_LOCAL = new TransmittableThreadLocal<>();

    private UserContext() {
    }

    public static void setUser(UserInfoDTO user) {
        USER_THREAD_LOCAL.set(user);
    }

    public static String getUserId() {
        UserInfoDTO userInfoDTO = USER_THREAD_LOCAL.get();
        return Optional.ofNullable(userInfoDTO).map(UserInfoDTO::getUserId).orElse(null);
    }

    public static Set<String> getRoles() {
        UserInfoDTO userInfoDTO = USER_THREAD_LOCAL.get();
        if (userInfoDTO == null || userInfoDTO.getRole() == null || userInfoDTO.getRole().isEmpty()) {
            return Collections.emptySet();
        }
        return Set.of(userInfoDTO.getRole().split(","));
    }

    public static String getDepartmentId() {
        UserInfoDTO userInfoDTO = USER_THREAD_LOCAL.get();
        return Optional.ofNullable(userInfoDTO).map(UserInfoDTO::getDepartmentId).orElse(null);
    }

    public static Set<String> getDomainId() {
        UserInfoDTO userInfoDTO = USER_THREAD_LOCAL.get();
        if (userInfoDTO == null || userInfoDTO.getDomainId() == null || userInfoDTO.getDomainId().isBlank()) {
            return Collections.emptySet();
        }
        return Set.of(userInfoDTO.getDomainId().split(","));
    }

    public static String getPrimaryDomainId() {
        UserInfoDTO userInfoDTO = USER_THREAD_LOCAL.get();
        return Optional.ofNullable(userInfoDTO)
                .map(UserInfoDTO::getDomainId)
                .filter(domainId -> !domainId.isBlank())
                .map(domainId -> domainId.split(",")[0].trim())
                .orElse(null);
    }

    public static String getRequestId() {
        UserInfoDTO userInfoDTO = USER_THREAD_LOCAL.get();
        return Optional.ofNullable(userInfoDTO).map(UserInfoDTO::getRequestId).orElse(null);
    }

    public static void removeUser() {
        USER_THREAD_LOCAL.remove();
    }
}

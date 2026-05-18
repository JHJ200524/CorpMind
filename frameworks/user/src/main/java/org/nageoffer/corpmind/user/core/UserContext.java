package org.nageoffer.corpmind.user.core;

import com.alibaba.ttl.TransmittableThreadLocal;
import java.util.Collections;
import java.util.Optional;
import java.util.Set;

/**
 * 当前请求用户上下文（基于 {@link TransmittableThreadLocal}，支持异步传递）。
 * <p>由网关过滤器从 HTTP 头写入，业务与数据层只读访问。
 * </p>
 */
public final class UserContext {

    private static final ThreadLocal<UserInfoDTO> USER_THREAD_LOCAL = new TransmittableThreadLocal<>();

    /** 工具类，禁止实例化。 */
    private UserContext() {
    }

    /** 绑定当前线程的用户快照。 */
    public static void setUser(UserInfoDTO user) {
        USER_THREAD_LOCAL.set(user);
    }

    /** 当前用户 ID，未绑定时为 null。 */
    public static String getUserId() {
        UserInfoDTO userInfoDTO = USER_THREAD_LOCAL.get();
        return Optional.ofNullable(userInfoDTO).map(UserInfoDTO::getUserId).orElse(null);
    }

    /** 角色编码集合（由逗号分隔的 role 字段解析）。 */
    public static Set<String> getRoles() {
        UserInfoDTO userInfoDTO = USER_THREAD_LOCAL.get();
        if (userInfoDTO == null || userInfoDTO.getRole() == null || userInfoDTO.getRole().isEmpty()) {
            return Collections.emptySet();
        }
        return Set.of(userInfoDTO.getRole().split(","));
    }

    /** 部门 ID。 */
    public static String getDepartmentId() {
        UserInfoDTO userInfoDTO = USER_THREAD_LOCAL.get();
        return Optional.ofNullable(userInfoDTO).map(UserInfoDTO::getDepartmentId).orElse(null);
    }

    /** 用户可访问的全部域 ID（逗号分隔）。 */
    public static Set<String> getDomainId() {
        UserInfoDTO userInfoDTO = USER_THREAD_LOCAL.get();
        if (userInfoDTO == null || userInfoDTO.getDomainId() == null || userInfoDTO.getDomainId().isBlank()) {
            return Collections.emptySet();
        }
        return Set.of(userInfoDTO.getDomainId().split(","));
    }

    /** 主域 ID：多域时取第一个，用于 RLS 与默认租户。 */
    public static String getPrimaryDomainId() {
        UserInfoDTO userInfoDTO = USER_THREAD_LOCAL.get();
        return Optional.ofNullable(userInfoDTO)
                .map(UserInfoDTO::getDomainId)
                .filter(domainId -> !domainId.isBlank())
                .map(domainId -> domainId.split(",")[0].trim())
                .orElse(null);
    }

    /** 网关透传的请求/链路 ID。 */
    public static String getRequestId() {
        UserInfoDTO userInfoDTO = USER_THREAD_LOCAL.get();
        return Optional.ofNullable(userInfoDTO).map(UserInfoDTO::getRequestId).orElse(null);
    }

    /** 清理当前线程用户上下文（过滤器 finally 中调用）。 */
    public static void removeUser() {
        USER_THREAD_LOCAL.remove();
    }
}

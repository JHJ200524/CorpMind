package org.nageoffer.corpmind.gateway.security.model;

import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 访问令牌内省（Introspect）后的用户主体快照。
 * <p>
 * 由 Auth 服务经 gRPC 返回，网关用于 RBAC 判权及向下游注入 {@code X-User-*} 头；
 * 不持久化，仅存在于单次请求链路中。
 * </p>
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AccessTokenPrincipal {

    /** 用户唯一标识（租户内）。 */
    private String userId;

    /** 登录名。 */
    private String username;

    /** 展示名（可为空）。 */
    private String displayName;

    /** 租户 / 业务域 ID。 */
    private String domainId;

    /** 部门 ID（可为空）。 */
    private String deptId;

    /** 角色编码列表，用于网关路由权限匹配。 */
    @Builder.Default
    private List<String> roleCodes = new ArrayList<>();

    /** 令牌版本号，用于登出/踢下线失效。 */
    private Long tokenVersion;

    /** JWT ID，用于幂等与审计关联。 */
    private String jti;
}

package org.nageoffer.corpmind.user.core;

/**
 * 网关与 BFF 约定的身份相关 HTTP 头名称。
 */
public class UserConstant {

    /** 用户 ID 头。 */
    public static final String HEADER_X_USER_ID = "X-User-ID";

    /** 租户/域 ID 头。 */
    public static final String HEADER_X_DOMAIN_ID = "X-Domain-ID";

    /** 部门 ID 头。 */
    public static final String HEADER_X_DEPT_ID = "X-Dept-ID";

    /** 角色编码列表头（逗号分隔）。 */
    public static final String HEADER_X_ROLE_CODES = "X-Role-Codes";

    /** 请求链路 ID 头。 */
    public static final String HEADER_X_REQUEST_ID = "X-Request-ID";

    private UserConstant() {
    }
}

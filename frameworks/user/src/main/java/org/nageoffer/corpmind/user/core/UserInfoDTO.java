package org.nageoffer.corpmind.user.core;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 网关注入的用户身份快照，与 {@link UserContext} 线程绑定。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserInfoDTO {

    /** 用户主键或业务 ID。 */
    private String userId;

    /** 部门 ID。 */
    private String departmentId;

    /** 角色列表，逗号分隔（与 {@link UserConstant#HEADER_X_ROLE_CODES} 一致）。 */
    private String role;

    /** 域 ID 列表，逗号分隔；首个为主域。 */
    private String domainId;

    /** 请求链路 ID，与 } 对齐。 */
    private String requestId;
}

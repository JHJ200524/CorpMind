package org.nageoffer.corpmind.gateway.model;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import lombok.Builder;

/**
 * 网关层用户身份主体信息
 * 作用：JWT 解析后封装的当前登录用户全量信息
 * 向下游微服务透传、网关鉴权、Spring Security 认证主体使用
 *
 * @param userId        用户ID
 * @param username      登录用户名/账号
 * @param displayName   用户展示昵称/真实姓名
 * @param domainId      租户/域ID（多租户隔离）
 * @param deptId        所属部门ID
 * @param roleCodes     角色编码集合，用于路由接口权限校验
 * @param tokenVersion  Token版本号，用于单点登录、强制下线
 * @param requestId     全链路请求唯一ID，日志链路追踪
 * @param jti           JWT 唯一标识，用于Token注销、黑名单管控
 */
@Builder
public record GatewayUserPrincipal(
        /** 用户唯一业务ID */
        String userId,
        /** 登录账号名 */
        String username,
        /** 用户展示名称（昵称/真实姓名） */
        String displayName,
        /** 租户/领域ID，多租户数据隔离 */
        String domainId,
        /** 所属部门ID */
        String deptId,
        /** 角色编码列表，网关鉴权、接口权限匹配使用 */
        List<String> roleCodes,
        /** Token版本号，更新版本可使历史Token失效，实现强制下线 */
        long tokenVersion,
        /** 链路追踪请求ID，贯穿网关到各微服务 */
        String requestId,
        /** JWT 唯一编号，用于Token拉黑、注销、会话管控 */
        String jti
) implements Serializable {

    /** 序列化版本号 */
    @Serial
    private static final long serialVersionUID = 1L;
}
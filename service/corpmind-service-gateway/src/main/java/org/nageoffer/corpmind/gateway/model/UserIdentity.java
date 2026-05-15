package org.nageoffer.corpmind.gateway.model;

import java.util.List;
import lombok.Builder;

/**
 * 用户身份信息实体
 * 用于：白名单用户、本地账号、登录认证时的用户信息载体
 */
@Builder
public record UserIdentity(
        /**
         * 用户唯一ID
         */
        String userId,

        /**
         * 登录账号（用户名/手机号/邮箱）
         */
        String username,

        /**
         * 用户显示名称（真实姓名/昵称）
         */
        String displayName,

        /**
         * 密码哈希值（BCrypt 加密存储）
         */
        String passwordHash,

        /**
         * 租户ID / 域ID（多租户隔离）
         */
        String domainId,

        /**
         * 部门ID
         */
        String deptId,

        /**
         * 角色编码列表，用于权限校验
         */
        List<String> roleCodes,

        /**
         * Token 版本号，用于强制下线旧 Token
         */
        long tokenVersion,

        /**
         * 账号是否启用
         * true：启用可登录
         * false：禁用无法登录
         */
        boolean enabled
) {
}
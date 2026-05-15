package org.nageoffer.corpmind.gateway.model;

import java.util.List;
import lombok.Builder;

/**
 * 路由权限规则实体
 * 用于定义：哪条【接口路径】+【请求方法】，允许哪些【角色】访问
 * 配合网关过滤器实现接口级细粒度权限控制
 */
@Builder
public record RoutePermissionRule(

        /**
         * 规则唯一标识
         * 用于区分、管理、缓存不同的权限规则
         */
        String id,

        /**
         * 接口路径匹配表达式
         * 支持 ANT 规则：
         * /api/v1/user/**
         * /api/v1/order/{id}
         */
        String pathPattern,

        /**
         * 允许的 HTTP 请求方法
         * 如 GET、POST、PUT、DELETE 等
         * 为空表示允许所有方法
         */
        List<String> methods,

        /**
         * 允许访问的角色列表
         * 满足【任意一个角色】即可访问该路径
         * 如 admin、user、operator 等
         */
        List<String> anyRole
) {
}
package org.nageoffer.corpmind.gateway.config;

import org.springframework.core.Ordered;

/**
 * 网关 {@link org.springframework.web.server.WebFilter} 执行顺序常量。
 * <p>
 * 顺序自高优先级到低优先级：请求头清洗 → 认证 → QPS 限流 → 对话并发。
 * 数值越小越先执行（参见 {@link Ordered#HIGHEST_PRECEDENCE}）。
 * </p>
 */
public final class FilterOrders {

    /** 剥离客户端伪造的内部透传头（用户、域、角色、请求 ID 等）。 */
    public static final int HEADER_SANITIZE = Ordered.HIGHEST_PRECEDENCE;

    /** Bearer 校验、路由权限与下游透传头注入。 */
    public static final int AUTHENTICATION = Ordered.HIGHEST_PRECEDENCE + 10;

    /** 基于 Redis 的令牌桶 QPS 限流。 */
    public static final int RATE_LIMIT = Ordered.HIGHEST_PRECEDENCE + 20;

    /** 对话流式/发送类接口的 Redis 并发许可。 */
    public static final int CONCURRENCY = Ordered.HIGHEST_PRECEDENCE + 30;

    private FilterOrders() {
    }
}

package org.nageoffer.corpmind.gray.core;

/**
 * 灰度开关与网关路由决策契约。
 */
public interface GrayDecisionService {

    /**
     * 某功能键是否对当前上下文命中灰度。
     *
     * @param featureKey 配置中的功能标识
     * @param context    决策上下文
     */
    boolean isEnabled(String featureKey, GrayContext context);

    /**
     * 根据灰度规则返回网关上游 URI；未命中时返回默认 URI。
     *
     * @param routeKey   路由配置键
     * @param defaultUri 非灰度 URI
     * @param context    决策上下文
     */
    String resolveGatewayUri(String routeKey, String defaultUri, GrayContext context);
}

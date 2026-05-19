package org.nageoffer.corpmind.gray.core;

import java.util.Map;

/**
 * 灰度决策输入上下文。
 *
 * @param environment 运行环境或 profile
 * @param domainId    租户 ID
 * @param userId      用户 ID
 * @param headers     请求头快照，用于规则匹配
 */
public record GrayContext(
        String environment,
        String domainId,
        String userId,
        Map<String, String> headers
) {
}

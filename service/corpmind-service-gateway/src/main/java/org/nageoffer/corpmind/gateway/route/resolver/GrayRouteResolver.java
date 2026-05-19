package org.nageoffer.corpmind.gateway.route.resolver;

import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.nageoffer.corpmind.gray.core.GrayContext;
import org.nageoffer.corpmind.gray.core.GrayDecisionService;
import org.springframework.stereotype.Component;

/**
 * 将灰度决策模块适配为网关路由 URI 解析器。
 */
@Component
@RequiredArgsConstructor
public class GrayRouteResolver {

    private final GrayDecisionService grayDecisionService;

    /**
     * <p><b>方法职责：</b>调用灰度框架解析网关应使用的下游 URI。</p>
     * <p><b>执行链路：</b>组装 {@link GrayContext} → {@link GrayDecisionService#resolveGatewayUri} → 封装 {@link GrayRouteDecision}。</p>
     * <p><b>异常兜底：</b>由 gray 模块实现决定；未捕获异常向上冒泡。</p>
     * <p><b>返回含义：</b>{@code resolvedUri} 为 LoadBalancer/Gateway 实际转发地址。</p>
     */
    public GrayRouteDecision resolve(String routeKey,
                                     String defaultUri,
                                     String domainId,
                                     String userId,
                                     Map<String, String> headers) {
        String resolvedUri = grayDecisionService.resolveGatewayUri(
                routeKey,
                defaultUri,
                new GrayContext(null, domainId, userId, headers)
        );
        return new GrayRouteDecision(routeKey, defaultUri, resolvedUri);
    }

    /**
     * 灰度路由解析结果。
     *
     * @param routeKey    路由键
     * @param defaultUri  配置默认 URI
     * @param resolvedUri 灰度决策后的实际 URI
     */
    public record GrayRouteDecision(String routeKey, String defaultUri, String resolvedUri) {
    }
}

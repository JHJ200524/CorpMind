package org.nageoffer.corpmind.gateway.traffic.limiter;

import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * 网关 QPS 限流应用服务端口。
 */
public interface GatewayRateLimitApplicationService {

    /**
     * <p><b>方法职责：</b>对当前 HTTP 交换给出是否限流及对外字段。</p>
     * <p><b>执行链路：</b>由 {@link org.nageoffer.corpmind.gateway.traffic.filter.GatewayRateLimitWebFilter} 在认证后调用。</p>
     * <p><b>异常兜底：</b>实现类应将基础设施错误收敛为 {@link RateLimitDecision}，避免过滤器链未处理异常。</p>
     * <p><b>返回含义：</b>见 {@link RateLimitDecision} 各字段；{@link RateLimitDecision#bypass()} 表示不介入。</p>
     */
    Mono<RateLimitDecision> check(ServerWebExchange exchange);

    /**
     * QPS 限流判定结果。
     *
     * @param matched            是否命中策略
     * @param allowed            命中后是否放行
     * @param unavailable        依赖不可用（503）
     * @param policyCode         指标/响应策略名
     * @param dimension          ip 或 user
     * @param limit              展示限额
     * @param retryAfterSeconds  Retry-After
     * @param message            503 文案
     */
    record RateLimitDecision(
            boolean matched,
            boolean allowed,
            boolean unavailable,
            String policyCode,
            String dimension,
            int limit,
            int retryAfterSeconds,
            String message
    ) {

        /**
         * <p><b>方法职责：</b>构造「未匹配任何 QPS 策略」的决策。</p>
         * <p><b>返回含义：</b>{@code matched=false, allowed=true}，过滤器应直接放行。</p>
         */
        public static RateLimitDecision bypass() {
            return new RateLimitDecision(false, true, false, null, null, 0, 0, null);
        }
    }
}

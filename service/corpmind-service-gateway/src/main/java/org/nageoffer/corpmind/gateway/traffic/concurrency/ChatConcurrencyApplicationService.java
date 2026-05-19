package org.nageoffer.corpmind.gateway.traffic.concurrency;

import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * 对话并发许可应用服务端口。
 */
public interface ChatConcurrencyApplicationService {

    /**
     * <p><b>方法职责：</b>尝试占用对话并发槽位并返回租约。</p>
     * <p><b>执行链路：</b>由 {@link org.nageoffer.corpmind.gateway.traffic.filter.ChatConcurrencyWebFilter} 在 QPS 之后调用。</p>
     * <p><b>异常兜底：</b>实现类将 Redis 失败映射为 {@code unavailable=true}。</p>
     * <p><b>返回含义：</b>见 {@link AcquireResult}；{@link AcquireResult#bypass()} 表示本过滤器不介入。</p>
     */
    Mono<AcquireResult> acquire(ServerWebExchange exchange);

    /**
     * <p><b>方法职责：</b>释放 acquire 返回的租约（幂等）。</p>
     * <p><b>执行链路：</b>请求正常结束、异常或取消时由 {@code Mono.usingWhen} 触发。</p>
     * <p><b>异常兜底：</b>实现类宜吞掉重复释放；严重错误可记录日志。</p>
     * <p><b>返回含义：</b>完成的 {@code Mono<Void>}。</p>
     */
    Mono<Void> release(PermitLease lease);

    /** Redis 并发租约：permitId + subjectKey。 */
    record PermitLease(String permitId, String subjectKey) {
    }

    /** acquire 阶段结果，供 Web 过滤器分支。 */
    record AcquireResult(
            boolean protectedRequest,
            boolean allowed,
            boolean unavailable,
            String policyCode,
            String dimension,
            int limit,
            int retryAfterSeconds,
            String message,
            PermitLease lease
    ) {

        /**
         * <p><b>返回含义：</b>{@code protectedRequest=false}，不占用、不释放 permit。</p>
         */
        public static AcquireResult bypass() {
            return new AcquireResult(false, true, false, null, null, 0, 0, null, null);
        }
    }
}

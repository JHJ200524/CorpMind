package org.nageoffer.corpmind.gateway.traffic.concurrency;

import lombok.RequiredArgsConstructor;
import org.nageoffer.corpmind.gateway.traffic.config.GatewayRateLimitProperties;
import org.nageoffer.corpmind.gateway.traffic.limiter.RateLimitPolicyMatcher;
import org.nageoffer.corpmind.gateway.traffic.support.ClientIpResolver;
import org.nageoffer.corpmind.gateway.traffic.support.PermitIdGenerator;
import org.nageoffer.corpmind.gateway.traffic.support.RateLimitMetrics;
import org.nageoffer.corpmind.user.core.UserConstant;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * {@link ChatConcurrencyApplicationService} 默认实现：Redis Lua 占用/释放对话并发 permit。
 */
@Service
@RequiredArgsConstructor
public class DefaultChatConcurrencyApplicationService implements ChatConcurrencyApplicationService {

    private final GatewayRateLimitProperties properties;
    private final RateLimitPolicyMatcher policyMatcher;
    private final ClientIpResolver clientIpResolver;
    private final PermitIdGenerator permitIdGenerator;
    private final ChatConcurrencyRedisScriptExecutor redisScriptExecutor;
    private final RateLimitMetrics metrics;

    /**
     * <p><b>方法职责：</b>对对话类 POST 请求尝试占用用户/全局并发槽位，并返回租约供过滤器在结束时释放。</p>
     * <p><b>执行链路：</b></p>
     * <ol>
     *   <li>开关关闭或路径不匹配 → {@link AcquireResult#bypass()}</li>
     *   <li>{@link #resolveSubjectKey} + {@link PermitIdGenerator#generate} → {@link ChatConcurrencyRedisScriptExecutor#acquire}</li>
     *   <li>脚本允许 → 带 {@link PermitLease} 的 allowed；拒绝 → 按 user/global 填 policyCode、limit</li>
     * </ol>
     * <p><b>异常兜底：</b>Redis 脚本失败 → {@code unavailable=true}、无 lease，由 {@link org.nageoffer.corpmind.gateway.traffic.filter.ChatConcurrencyWebFilter} 写 503。</p>
     * <p><b>返回含义：</b>{@link AcquireResult#protectedRequest()} 为 false 表示未介入；为 true 时 {@code allowed} 决定是否继续转发，{@code lease} 非空表示占用成功需在 finally 路径 release。</p>
     */
    @Override
    public Mono<AcquireResult> acquire(ServerWebExchange exchange) {
        if (!properties.isEnabled() || !policyMatcher.requiresChatConcurrency(exchange.getRequest())) {
            return Mono.just(AcquireResult.bypass());
        }
        String subjectKey = resolveSubjectKey(exchange);
        String permitId = permitIdGenerator.generate(exchange.getRequest());
        return redisScriptExecutor.acquire(permitId, subjectKey, exchange.getRequest().getPath().value())
                .map(result -> {
                    if (result.allowed()) {
                        metrics.recordAllowed(RateLimitPolicyMatcher.POLICY_CHAT_CONCURRENCY_USER);
                        return new AcquireResult(true, true, false,
                                RateLimitPolicyMatcher.POLICY_CHAT_CONCURRENCY_USER, "user",
                                properties.getConcurrency().getChat().getPerUser(),
                                properties.getRetryAfterSeconds().getConcurrency(), null, result.lease());
                    }
                    String policyCode = "global".equals(result.blockedDimension())
                            ? RateLimitPolicyMatcher.POLICY_CHAT_CONCURRENCY_GLOBAL
                            : RateLimitPolicyMatcher.POLICY_CHAT_CONCURRENCY_USER;
                    int limit = "global".equals(result.blockedDimension())
                            ? properties.getConcurrency().getChat().getGlobal()
                            : properties.getConcurrency().getChat().getPerUser();
                    metrics.recordBlocked(policyCode);
                    return new AcquireResult(true, false, false, policyCode, result.blockedDimension(), limit,
                            properties.getRetryAfterSeconds().getConcurrency(), "请求过于频繁，请稍后重试", null);
                })
                .onErrorResume(error -> {
                    metrics.recordUnavailable(RateLimitPolicyMatcher.POLICY_CHAT_CONCURRENCY_USER);
                    return Mono.just(new AcquireResult(true, false, true,
                            RateLimitPolicyMatcher.POLICY_CHAT_CONCURRENCY_USER, "user",
                            properties.getConcurrency().getChat().getPerUser(),
                            properties.getRetryAfterSeconds().getConcurrency(),
                            "Rate limit dependency unavailable, please retry later", null));
                });
    }

    /**
     * <p><b>方法职责：</b>归还 acquire 获得的并发 permit（幂等）。</p>
     * <p><b>执行链路：</b>委托 {@link ChatConcurrencyRedisScriptExecutor#release} 执行 release Lua。</p>
     * <p><b>异常兜底：</b>由 executor 在 boundedElastic 上执行；错误向上传播，由 {@code Mono.usingWhen} 取消路径仍尝试 release。</p>
     * <p><b>返回含义：</b>完成的 {@code Mono<Void>}，不携带业务数据。</p>
     */
    @Override
    public Mono<Void> release(PermitLease lease) {
        return redisScriptExecutor.release(lease);
    }

    /**
     * <p><b>方法职责：</b>确定 Redis 并发计数使用的主体维度键。</p>
     * <p><b>执行链路：</b>有 {@code X-User-Id} → {@code user:{id}}；否则 {@code ip:{resolved}}。</p>
     * <p><b>异常兜底：</b>无。</p>
     * <p><b>返回含义：</b>与 acquire/release Lua 中 userKey 前缀一致的主体键（不含 {@code gw:chat:permits:} 前缀）。</p>
     */
    private String resolveSubjectKey(ServerWebExchange exchange) {
        String userId = exchange.getRequest().getHeaders().getFirst(UserConstant.HEADER_X_USER_ID);
        if (StringUtils.hasText(userId)) {
            return "user:" + userId;
        }
        return "ip:" + clientIpResolver.resolve(exchange.getRequest());
    }
}

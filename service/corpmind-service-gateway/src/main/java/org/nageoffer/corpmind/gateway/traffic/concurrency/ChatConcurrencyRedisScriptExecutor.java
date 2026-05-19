package org.nageoffer.corpmind.gateway.traffic.concurrency;

import java.time.Instant;
import java.util.List;
import org.nageoffer.corpmind.gateway.traffic.config.GatewayRateLimitProperties;
import org.nageoffer.corpmind.gateway.traffic.support.RateLimitMetrics;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * 在 Redis 上执行对话并发 acquire/release Lua 脚本的基础设施组件。
 */
@Component
public class ChatConcurrencyRedisScriptExecutor {

    private final StringRedisTemplate stringRedisTemplate;
    private final DefaultRedisScript<List> acquireScript;
    private final DefaultRedisScript<List> releaseScript;
    private final GatewayRateLimitProperties properties;
    private final RateLimitMetrics metrics;

    /**
     * @param stringRedisTemplate           Redis 模板
     * @param chatConcurrencyAcquireScript  占用脚本 Bean
     * @param chatConcurrencyReleaseScript  释放脚本 Bean
     * @param properties                    并发阈值与 TTL
     * @param metrics                       指标上报
     */
    public ChatConcurrencyRedisScriptExecutor(StringRedisTemplate stringRedisTemplate,
                                              DefaultRedisScript<List> chatConcurrencyAcquireScript,
                                              DefaultRedisScript<List> chatConcurrencyReleaseScript,
                                              GatewayRateLimitProperties properties,
                                              RateLimitMetrics metrics) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.acquireScript = chatConcurrencyAcquireScript;
        this.releaseScript = chatConcurrencyReleaseScript;
        this.properties = properties;
        this.metrics = metrics;
    }

    /**
     * <p><b>方法职责：</b>在 Redis 中原子占用用户/全局并发槽（含幂等 permit）。</p>
     * <p><b>执行链路：</b>{@code boundedElastic} 上执行 {@link #executeAcquire} → 解析 Lua 返回数组。</p>
     * <p><b>异常兜底：</b>脚本返回格式异常 → {@link IllegalStateException}，由上层 acquire 转为 unavailable。</p>
     * <p><b>返回含义：</b>{@link AcquireResult#allowed()} 为 true 时携带 {@link ChatConcurrencyApplicationService.PermitLease}。</p>
     */
    public Mono<AcquireResult> acquire(String permitId, String subjectKey, String routeTag) {
        return Mono.fromCallable(() -> executeAcquire(permitId, subjectKey, routeTag)).subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * <p><b>方法职责：</b>释放先前占用的 permit，恢复用户/全局计数。</p>
     * <p><b>执行链路：</b>{@code fromRunnable(executeRelease)} → boundedElastic → {@code then()}。</p>
     * <p><b>异常兜底：</b>Redis 异常向上传播；过滤器 cancel 路径仍会触发 release。</p>
     * <p><b>返回含义：</b>完成的 {@code Mono<Void>}，无业务载荷。</p>
     */
    public Mono<Void> release(ChatConcurrencyApplicationService.PermitLease lease) {
        return Mono.fromRunnable(() -> executeRelease(lease.permitId(), lease.subjectKey()))
                .subscribeOn(Schedulers.boundedElastic())
                .then();
    }

    /**
     * <p><b>方法职责：</b>同步执行 acquire Lua 并解释 {@code [allowed, userCount, globalCount, reasonCode]}。</p>
     * <p><b>执行链路：</b>组装 KEYS/ARGV → {@code stringRedisTemplate.execute} → 更新全局 gauge → allowed/blocked 工厂方法。</p>
     * <p><b>异常兜底：</b>results 长度不足抛 {@link IllegalStateException}。</p>
     * <p><b>返回含义：</b>reasonCode 1=user 满，2=global 满；allowed 时 reasonCode=0。</p>
     */
    private AcquireResult executeAcquire(String permitId, String subjectKey, String routeTag) {
        List<Long> results = stringRedisTemplate.execute(
                acquireScript,
                List.of(userPermitsKey(subjectKey), globalPermitsKey(), permitKey(permitId)),
                permitId,
                subjectKey,
                routeTag,
                Instant.now().toString(),
                Long.toString(properties.getConcurrency().getTtl().toSeconds()),
                Integer.toString(properties.getConcurrency().getChat().getPerUser()),
                Integer.toString(properties.getConcurrency().getChat().getGlobal())
        );
        if (results == null || results.size() < 4) {
            throw new IllegalStateException("Unexpected acquire result from Redis");
        }
        boolean allowed = results.get(0) == 1L;
        int userCurrent = results.get(1).intValue();
        int globalCurrent = results.get(2).intValue();
        int reasonCode = results.get(3).intValue();
        metrics.updateChatGlobalCurrent(globalCurrent);
        if (allowed) {
            return AcquireResult.allowed(new ChatConcurrencyApplicationService.PermitLease(permitId, subjectKey),
                    userCurrent, globalCurrent);
        }
        if (reasonCode == 1) {
            return AcquireResult.blocked("user", userCurrent, globalCurrent);
        }
        return AcquireResult.blocked("global", userCurrent, globalCurrent);
    }

    /**
     * <p><b>方法职责：</b>同步执行 release Lua，回收 permit 占用的集合位。</p>
     * <p><b>执行链路：</b>KEYS 与 acquire 一致 → execute → 可选 {@link RateLimitMetrics#updateChatGlobalCurrent}。</p>
     * <p><b>异常兜底：</b>无；Redis 异常向上抛。</p>
     * <p><b>返回含义：</b>void。</p>
     */
    private void executeRelease(String permitId, String subjectKey) {
        List<Long> results = stringRedisTemplate.execute(
                releaseScript,
                List.of(userPermitsKey(subjectKey), globalPermitsKey(), permitKey(permitId)),
                permitId
        );
        if (results != null && results.size() > 2) {
            metrics.updateChatGlobalCurrent(results.get(2).intValue());
        }
    }

    private String userPermitsKey(String subjectKey) {
        return "gw:chat:permits:user:" + subjectKey;
    }

    private String globalPermitsKey() {
        return "gw:chat:permits:global";
    }

    private String permitKey(String permitId) {
        return "gw:chat:permit:" + permitId;
    }

    public record AcquireResult(
            boolean allowed,
            String blockedDimension,
            int userCurrent,
            int globalCurrent,
            ChatConcurrencyApplicationService.PermitLease lease
    ) {

        public static AcquireResult allowed(ChatConcurrencyApplicationService.PermitLease lease,
                                            int userCurrent,
                                            int globalCurrent) {
            return new AcquireResult(true, null, userCurrent, globalCurrent, lease);
        }

        public static AcquireResult blocked(String blockedDimension, int userCurrent, int globalCurrent) {
            return new AcquireResult(false, blockedDimension, userCurrent, globalCurrent, null);
        }
    }
}

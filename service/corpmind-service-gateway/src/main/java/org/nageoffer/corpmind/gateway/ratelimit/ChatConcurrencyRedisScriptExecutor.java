package org.nageoffer.corpmind.gateway.ratelimit;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.nageoffer.corpmind.gateway.config.GatewayRateLimitProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * 聊天生成接口并发 permit 的 Redis/Lua 执行器。
 * <p>
 * 在 boundedElastic 线程池上同步调用 Redis，避免阻塞 Netty 事件循环；
 * acquire/release 与 {@link ChatConcurrencyWebFilter} 的 {@code Mono.usingWhen} 生命周期绑定。
 * </p>
 */
@Component
public class ChatConcurrencyRedisScriptExecutor {

    private static final Logger log = LoggerFactory.getLogger(ChatConcurrencyRedisScriptExecutor.class);

    /** 同步 Redis 访问模板。 */
    private final StringRedisTemplate stringRedisTemplate;

    /** 申请 permit 脚本 Bean。 */
    private final DefaultRedisScript<List<Long>> acquireScript;

    /** 释放 permit 脚本 Bean。 */
    private final DefaultRedisScript<List<Long>> releaseScript;

    /** TTL 与 per-user/global 上限。 */
    private final GatewayRateLimitProperties properties;

    /** 并发 gauge 与计数器。 */
    private final RateLimitMetrics metrics;

    /**
     * @param stringRedisTemplate              Redis 字符串操作
     * @param chatConcurrencyAcquireScript     申请脚本
     * @param chatConcurrencyReleaseScript     释放脚本
     * @param properties                       限流配置
     * @param metrics                          指标上报
     */
    public ChatConcurrencyRedisScriptExecutor(StringRedisTemplate stringRedisTemplate,
                                              DefaultRedisScript<List<Long>> chatConcurrencyAcquireScript,
                                              DefaultRedisScript<List<Long>> chatConcurrencyReleaseScript,
                                              GatewayRateLimitProperties properties,
                                              RateLimitMetrics metrics) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.acquireScript = chatConcurrencyAcquireScript;
        this.releaseScript = chatConcurrencyReleaseScript;
        this.properties = properties;
        this.metrics = metrics;
    }

    /**
     * 异步申请聊天并发 permit（内部阻塞 Redis，运行在 boundedElastic）。
     *
     * @param permitId   单次请求唯一 permit，通常来自 {@link PermitIdGenerator}
     * @param subjectKey 限流主体，如 uid:123 或 ip:1.2.3.4
     * @param routeTag   路由标识，写入 permit 元数据便于排查
     * @return 是否允许及当前占用计数
     */
    public Mono<AcquireResult> acquire(String permitId, String subjectKey, String routeTag) {
        // 从配置读取 TTL 与上限
        Duration ttl = properties.getConcurrency().getTtl();
        int perUser = properties.getConcurrency().getChat().getPerUser();
        int global = properties.getConcurrency().getChat().getGlobal();
        // 包装阻塞 Redis 调用为响应式 Mono
        return Mono.fromCallable(() -> executeAcquire(permitId, subjectKey, routeTag, ttl, perUser, global))
                .subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 释放已持有的 permit；失败时记录日志并吞掉错误，避免影响响应收尾。
     *
     * @param lease acquire 成功时返回的租约
     */
    public Mono<Void> release(PermitLease lease) {
        return Mono.fromCallable(() -> executeRelease(lease.permitId(), lease.subjectKey()))
                .subscribeOn(Schedulers.boundedElastic())
                .doOnSuccess(result -> {
                    // 统计是否真正从 Redis 删除了 permit
                    metrics.recordPermitRelease(result.released());
                    metrics.updateChatGlobalCurrent(result.globalCurrent());
                })
                .doOnError(error -> log.error("Release chat permit failed, permitId={}, subjectKey={}", lease.permitId(), lease.subjectKey(), error))
                .onErrorResume(error -> Mono.empty())
                .then();
    }

    /**
     * 同步执行 acquire Lua，解析返回的四个 long。
     */
    private AcquireResult executeAcquire(String permitId,
                                         String subjectKey,
                                         String routeTag,
                                         Duration ttl,
                                         int perUser,
                                         int global) {
        // KEYS: 用户集合、全局集合、permit 详情；ARGV: permitId、subject、route、时间、ttl秒、上限
        List<Long> results = stringRedisTemplate.execute(
                acquireScript,
                List.of(userPermitsKey(subjectKey), globalPermitsKey(), permitKey(permitId)),
                permitId,
                subjectKey,
                routeTag,
                Instant.now().toString(),
                Long.toString(ttl.toSeconds()),
                Integer.toString(perUser),
                Integer.toString(global)
        );
        if (results == null || results.size() < 4) {
            throw new IllegalStateException("Unexpected acquire result from Redis");
        }
        boolean allowed = results.get(0) == 1L;
        int userCurrent = results.get(1).intValue();
        int globalCurrent = results.get(2).intValue();
        int reasonCode = results.get(3).intValue();
        // 更新 Micrometer 全局并发 gauge
        metrics.updateChatGlobalCurrent(globalCurrent);
        if (allowed) {
            return AcquireResult.allowed(new PermitLease(permitId, subjectKey), userCurrent, globalCurrent);
        }
        if (reasonCode == 1) {
            return AcquireResult.blocked("user", userCurrent, globalCurrent);
        }
        if (reasonCode == 2) {
            return AcquireResult.blocked("global", userCurrent, globalCurrent);
        }
        throw new IllegalStateException("Unexpected acquire reject reason: " + reasonCode);
    }

    /**
     * 同步执行 release Lua。
     */
    private ReleaseResult executeRelease(String permitId, String subjectKey) {
        List<Long> results = stringRedisTemplate.execute(
                releaseScript,
                List.of(userPermitsKey(subjectKey), globalPermitsKey(), permitKey(permitId)),
                permitId
        );
        if (results == null || results.size() < 3) {
            throw new IllegalStateException("Unexpected release result from Redis");
        }
        return new ReleaseResult(results.get(0) == 1L, results.get(1).intValue(), results.get(2).intValue());
    }

    /** Redis 键：某 subject 当前持有的 permitId 集合。 */
    private String userPermitsKey(String subjectKey) {
        return "gw:chat:permits:user:" + subjectKey;
    }

    /** Redis 键：全站聊天 permitId 集合。 */
    private String globalPermitsKey() {
        return "gw:chat:permits:global";
    }

    /** Redis 键：单个 permit 的元数据哈希。 */
    private String permitKey(String permitId) {
        return "gw:chat:permit:" + permitId;
    }

    /**
     * 成功 acquire 后需在请求结束时 release 的租约凭证。
     *
     * @param permitId   permit 唯一 ID
     * @param subjectKey 与 acquire 时一致的用户/IP 键
     */
    public record PermitLease(String permitId, String subjectKey) {
    }

    /**
     * acquire 脚本执行结果。
     *
     * @param allowed           是否允许进入下游
     * @param blockedDimension  拒绝时为 user 或 global
     * @param userCurrent       用户维度当前占用数
     * @param globalCurrent     全局当前占用数
     * @param lease             允许时非 null，供 release 使用
     */
    public record AcquireResult(
            boolean allowed,
            String blockedDimension,
            int userCurrent,
            int globalCurrent,
            PermitLease lease
    ) {

        public static AcquireResult allowed(PermitLease lease, int userCurrent, int globalCurrent) {
            return new AcquireResult(true, null, userCurrent, globalCurrent, lease);
        }

        public static AcquireResult blocked(String blockedDimension, int userCurrent, int globalCurrent) {
            return new AcquireResult(false, blockedDimension, userCurrent, globalCurrent, null);
        }
    }

    /**
     * release 脚本执行结果。
     *
     * @param released      是否从 Redis 删除了 permit 记录
     * @param userCurrent   释放后用户集合大小
     * @param globalCurrent 释放后全局集合大小
     */
    public record ReleaseResult(boolean released, int userCurrent, int globalCurrent) {
    }
}

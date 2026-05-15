package org.nageoffer.corpmind.gateway.config;



import java.util.List;

import org.nageoffer.corpmind.gateway.core.UserConstant;

import org.nageoffer.corpmind.gateway.ratelimit.ClientIpResolver;

import org.springframework.boot.context.properties.EnableConfigurationProperties;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;

import org.springframework.context.annotation.Bean;

import org.springframework.context.annotation.Configuration;

import org.springframework.data.redis.core.script.DefaultRedisScript;

import org.springframework.util.StringUtils;

import reactor.core.publisher.Mono;



/**

 * 网关限流 Bean 注册：KeyResolver、聊天并发 Lua 脚本。

 * <p>QPS 使用 {@link org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter}；

 * 聊天并发由 {@link org.nageoffer.corpmind.gateway.ratelimit.ChatConcurrencyRedisScriptExecutor} 执行本配置中的脚本。

 * </p>

 */

@Configuration

@EnableConfigurationProperties(GatewayRateLimitProperties.class)

public class GatewayRateLimitConfig {



    /**

     * 按客户端 IP 解析限流键，前缀 {@code ip:}，供登录/刷新等匿名接口使用。

     */

    @Bean("clientIpKeyResolver")

    public KeyResolver clientIpKeyResolver(ClientIpResolver clientIpResolver) {

        // 从可信代理头或 RemoteAddress 解析 IP 并加维度前缀

        return exchange -> Mono.just("ip:" + clientIpResolver.resolve(exchange.getRequest()));

    }



    /**

     * 优先用户 ID，否则回落 IP；供已鉴权业务 API 的 QPS 与并发键。

     */

    @Bean("userOrIpKeyResolver")

    public KeyResolver userOrIpKeyResolver(ClientIpResolver clientIpResolver) {

        return exchange -> {

            // 网关在 JWT 校验通过后注入的用户头

            String userId = exchange.getRequest().getHeaders().getFirst(UserConstant.HEADER_X_USER_ID);

            if (StringUtils.hasText(userId)) {

                // 已登录：按用户维度限流

                return Mono.just("uid:" + userId);

            }

            // 未登录：与 IP 策略一致

            return Mono.just("ip:" + clientIpResolver.resolve(exchange.getRequest()));

        };

    }



    /**

     * 申请聊天并发 permit 的 Lua：幂等重入、per-user/global 上限、写入 permit 哈希。

     * <p>KEYS[1]=用户 permit 集合，KEYS[2]=全局集合，KEYS[3]=permit 详情键；

     * 返回 {@code {allowed, userCount, globalCount, reasonCode}}，reasonCode 0=通过，1=用户满，2=全局满。

     * </p>

     */

    @Bean

    @SuppressWarnings("unchecked")

    public DefaultRedisScript<List<Long>> chatConcurrencyAcquireScript() {

        DefaultRedisScript<List<Long>> script = new DefaultRedisScript<>();

        script.setResultType((Class<List<Long>>) (Class<?>) List.class);

        script.setScriptText("""

                if redis.call('EXISTS', KEYS[3]) == 1 then

                    local userCount = redis.call('SCARD', KEYS[1])

                    local globalCount = redis.call('SCARD', KEYS[2])

                    return {1, userCount, globalCount, 0}

                end

                local userCount = redis.call('SCARD', KEYS[1])

                if userCount >= tonumber(ARGV[6]) then

                    local globalCount = redis.call('SCARD', KEYS[2])

                    return {0, userCount, globalCount, 1}

                end

                local globalCount = redis.call('SCARD', KEYS[2])

                if globalCount >= tonumber(ARGV[7]) then

                    return {0, userCount, globalCount, 2}

                end

                redis.call('SADD', KEYS[1], ARGV[1])

                redis.call('EXPIRE', KEYS[1], tonumber(ARGV[5]))

                redis.call('SADD', KEYS[2], ARGV[1])

                redis.call('EXPIRE', KEYS[2], tonumber(ARGV[5]))

                redis.call('HSET', KEYS[3], 'permitId', ARGV[1], 'userKey', ARGV[2], 'route', ARGV[3], 'createdAt', ARGV[4])

                redis.call('EXPIRE', KEYS[3], tonumber(ARGV[5]))

                return {1, redis.call('SCARD', KEYS[1]), redis.call('SCARD', KEYS[2]), 0}

                """);

        return script;

    }



    /**

     * 释放聊天并发 permit：从用户/全局集合移除 permitId 并删除详情键。

     * <p>返回 {@code {released, userCount, globalCount}}，released=1 表示本次确实释放了占用。

     * </p>

     */

    @Bean

    @SuppressWarnings("unchecked")

    public DefaultRedisScript<List<Long>> chatConcurrencyReleaseScript() {

        DefaultRedisScript<List<Long>> script = new DefaultRedisScript<>();

        script.setResultType((Class<List<Long>>) (Class<?>) List.class);

        script.setScriptText("""

                if redis.call('EXISTS', KEYS[3]) == 0 then

                    local userCount = redis.call('SCARD', KEYS[1])

                    local globalCount = redis.call('SCARD', KEYS[2])

                    return {0, userCount, globalCount}

                end

                redis.call('SREM', KEYS[1], ARGV[1])

                redis.call('SREM', KEYS[2], ARGV[1])

                redis.call('DEL', KEYS[3])

                return {1, redis.call('SCARD', KEYS[1]), redis.call('SCARD', KEYS[2])}

                """);

        return script;

    }

}


package org.nageoffer.corpmind.gateway.bootstrap.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.nageoffer.corpmind.gateway.auth.infrastructure.config.GatewayAuthProperties;
import org.nageoffer.corpmind.gateway.config.GatewayAuthGrpcProperties;
import org.nageoffer.corpmind.gateway.config.GatewaySecurityProperties;
import org.nageoffer.corpmind.gateway.route.config.GatewayRouteProperties;
import org.nageoffer.corpmind.gateway.traffic.config.GatewayRateLimitProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.codec.json.Jackson2JsonDecoder;
import org.springframework.http.codec.json.Jackson2JsonEncoder;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

/**
 * 网关引导配置：安全链、限流/并发 Redis 脚本、JSON 编解码器及配置属性启用。
 * <p>
 * 业务认证由自定义 {@link org.nageoffer.corpmind.gateway.security.filter.GatewayAuthenticationFilter} 完成，
 * Spring Security 仅关闭 CSRF/表单登录并放行所有交换。
 * </p>
 */
@Configuration
@EnableWebFluxSecurity
@EnableConfigurationProperties({
        GatewayAuthProperties.class,
        GatewayAuthGrpcProperties.class,
        GatewaySecurityProperties.class,
        GatewayRouteProperties.class,
        GatewayRateLimitProperties.class
})
public class GatewayBootstrapConfiguration {

    /**
     * <p><b>方法职责：</b>提供不与自定义认证冲突的 Spring Security 过滤器链占位。</p>
     * <p><b>执行链路：</b>禁用 CSRF/Basic/Form → 全部 exchange permitAll。</p>
     * <p><b>异常兜底：</b>无。</p>
     * <p><b>返回含义：</b>注册到容器的 {@link SecurityWebFilterChain}，不执行 Bearer 校验。</p>
     */
    @Bean
    public SecurityWebFilterChain gatewaySecurityWebFilterChain(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .authorizeExchange(exchange -> exchange.anyExchange().permitAll())
                .build();
    }

    /**
     * <p><b>方法职责：</b>注册对话并发占用 Lua 脚本 Bean。</p>
     * <p><b>执行链路：</b>由 {@link org.nageoffer.corpmind.gateway.traffic.concurrency.ChatConcurrencyRedisScriptExecutor} 在 acquire 时执行。</p>
     * <p><b>异常兜底：</b>脚本语法错误在启动期暴露。</p>
     * <p><b>返回含义：</b>Redis 返回 {@code [allowed, userCount, globalCount, reasonCode]} 四元组。</p>
     */
    @Bean
    public DefaultRedisScript<List> chatConcurrencyAcquireScript() {
        DefaultRedisScript<List> script = new DefaultRedisScript<>();
        script.setResultType(List.class);
        script.setScriptText("""
                local userKey = KEYS[1]
                local globalKey = KEYS[2]
                local permitKey = KEYS[3]
                local permitId = ARGV[1]
                local subjectKey = ARGV[2]
                local routeTag = ARGV[3]
                local now = ARGV[4]
                local ttl = tonumber(ARGV[5])
                local perUserLimit = tonumber(ARGV[6])
                local globalLimit = tonumber(ARGV[7])
                local existing = redis.call('EXISTS', permitKey)
                local userCurrent = redis.call('SCARD', userKey)
                local globalCurrent = redis.call('SCARD', globalKey)
                if existing == 1 then
                    return {1, userCurrent, globalCurrent, 0}
                end
                if userCurrent >= perUserLimit then
                    return {0, userCurrent, globalCurrent, 1}
                end
                if globalCurrent >= globalLimit then
                    return {0, userCurrent, globalCurrent, 2}
                end
                redis.call('SADD', userKey, permitId)
                redis.call('SADD', globalKey, permitId)
                redis.call('HSET', permitKey, 'permitId', permitId, 'subjectKey', subjectKey, 'routeTag', routeTag, 'createdAt', now)
                redis.call('EXPIRE', userKey, ttl)
                redis.call('EXPIRE', globalKey, ttl)
                redis.call('EXPIRE', permitKey, ttl)
                return {1, userCurrent + 1, globalCurrent + 1, 0}
                """);
        return script;
    }

    /**
     * <p><b>方法职责：</b>注册对话并发释放 Lua 脚本 Bean。</p>
     * <p><b>执行链路：</b>请求结束由 executor {@link org.nageoffer.corpmind.gateway.traffic.concurrency.ChatConcurrencyRedisScriptExecutor#release} 调用。</p>
     * <p><b>异常兜底：</b>无。</p>
     * <p><b>返回含义：</b>Redis 返回 {@code [released, userCount, globalCount]}。</p>
     */
    @Bean
    public DefaultRedisScript<List> chatConcurrencyReleaseScript() {
        DefaultRedisScript<List> script = new DefaultRedisScript<>();
        script.setResultType(List.class);
        script.setScriptText("""
                local userKey = KEYS[1]
                local globalKey = KEYS[2]
                local permitKey = KEYS[3]
                local permitId = ARGV[1]
                local released = 0
                if redis.call('EXISTS', permitKey) == 1 then
                    released = 1
                end
                redis.call('SREM', userKey, permitId)
                redis.call('SREM', globalKey, permitId)
                redis.call('DEL', permitKey)
                return {released, redis.call('SCARD', userKey), redis.call('SCARD', globalKey)}
                """);
        return script;
    }

    /**
     * <p><b>方法职责：</b>统一 WebFlux JSON 编码与限流响应序列化配置。</p>
     * <p><b>返回含义：</b>注入容器的 {@link Jackson2JsonEncoder}。</p>
     */
    @Bean
    public Jackson2JsonEncoder gatewayJsonEncoder(ObjectMapper objectMapper) {
        return new Jackson2JsonEncoder(objectMapper);
    }

    /**
     * <p><b>方法职责：</b>统一 WebFlux JSON 解码配置。</p>
     * <p><b>返回含义：</b>注入容器的 {@link Jackson2JsonDecoder}。</p>
     */
    @Bean
    public Jackson2JsonDecoder gatewayJsonDecoder(ObjectMapper objectMapper) {
        return new Jackson2JsonDecoder(objectMapper);
    }
}

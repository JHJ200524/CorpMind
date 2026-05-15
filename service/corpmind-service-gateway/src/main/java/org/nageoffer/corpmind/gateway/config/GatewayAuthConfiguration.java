package org.nageoffer.corpmind.gateway.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import javax.crypto.SecretKey;
import io.jsonwebtoken.security.Keys;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.data.redis.listener.adapter.MessageListenerAdapter;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.codec.ServerCodecConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * 网关认证相关 Bean：密码编码、JWT 密钥、微信 WebClient、路由权限缓存、RT 旋转 Lua、Redis 广播监听。
 */
@Configuration
@EnableConfigurationProperties(GatewayAuthProperties.class)
public class GatewayAuthConfiguration {

    /** 密码登录使用 BCrypt 校验白名单用户 passwordHash。 */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** HS256 密钥：配置 secret 不足 32 字节时右侧补零至 32。 */
    @Bean
    public SecretKey gatewayJwtSecretKey(GatewayAuthProperties properties) {
        byte[] secretBytes = properties.getJwt().getSecret().getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < 32) {
            secretBytes = Arrays.copyOf(secretBytes, 32);
        }
        return Keys.hmacShaKeyFor(secretBytes);
    }

    @Bean
    public WebClient wechatOAuthWebClient(ServerCodecConfigurer serverCodecConfigurer) {
        return WebClient.builder()
                .codecs(codecs -> codecs.defaultCodecs().maxInMemorySize(1024 * 1024))
                .build();
    }

    @Bean
    public CaffeineCacheManager routePermissionCacheManager(GatewayAuthProperties properties) {
        CaffeineCacheManager manager = new CaffeineCacheManager("gatewayRoutePermissions");
        manager.setAsyncCacheMode(false);
        manager.setAllowNullValues(false);
        manager.setCaffeine(com.github.benmanes.caffeine.cache.Caffeine.newBuilder()
                .expireAfterWrite(properties.getRoutePermissions().getCacheTtl()));
        return manager;
    }

    @Bean
    public DefaultRedisScript<Long> refreshTokenReserveScript() {
        DefaultRedisScript<Long> script = new DefaultRedisScript<>();
        script.setResultType(Long.class);
        script.setScriptText("""
                local status = redis.call('HGET', KEYS[1], 'status')
                if not status then
                    return -1
                end
                if status == 'active' then
                    redis.call('HSET', KEYS[1], 'status', 'using', 'updated_at', ARGV[1])
                    return 1
                end
                if status == 'using' then
                    return 0
                end
                return 2
                """);
        return script;
    }

    @Bean
    public RedisMessageListenerContainer redisMessageListenerContainer(RedisConnectionFactory connectionFactory,
                                                                       MessageListenerAdapter routePermissionListenerAdapter,
                                                                       GatewayAuthProperties properties) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(connectionFactory);
        container.addMessageListener(routePermissionListenerAdapter,
                new ChannelTopic(properties.getRoutePermissions().getRedisChannel()));
        Executor executor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "route-permission-cache-listener");
            thread.setDaemon(true);
            return thread;
        });
        container.setTaskExecutor(executor);
        return container;
    }

    @Bean
    public MessageListenerAdapter routePermissionListenerAdapter(org.nageoffer.corpmind.gateway.service.impl.RoutePermissionCacheInvalidationListener listener) {
        return new MessageListenerAdapter(listener, "onMessage");
    }

    @Bean
    public org.nageoffer.corpmind.gateway.service.impl.RoutePermissionCacheInvalidationListener routePermissionCacheInvalidationListener(
            org.nageoffer.corpmind.gateway.service.RouteAuthorizationService routeAuthorizationService) {
        return new org.nageoffer.corpmind.gateway.service.impl.RoutePermissionCacheInvalidationListener(routeAuthorizationService);
    }
}

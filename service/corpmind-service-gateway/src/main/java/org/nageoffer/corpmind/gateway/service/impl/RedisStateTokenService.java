package org.nageoffer.corpmind.gateway.service.impl;

import java.time.Duration;
import org.nageoffer.corpmind.gateway.config.GatewayAuthProperties;
import org.nageoffer.corpmind.gateway.service.JwtTokenService;
import org.nageoffer.corpmind.gateway.service.StateTokenService;
import org.nageoffer.corpmind.convention.exception.ClientException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * {@link StateTokenService} 实现：JWT 承载 state 内容，Redis 记录一次性消费标记。
 */
@Service
public class RedisStateTokenService implements StateTokenService {

    private final JwtTokenService jwtTokenService;

    private final StringRedisTemplate stringRedisTemplate;

    private final GatewayAuthProperties properties;

    /**
     * @param jwtTokenService      生成与解析 state JWT
     * @param stringRedisTemplate 记录 stateId 待消费状态
     * @param properties          state TTL 等配置
     */
    public RedisStateTokenService(JwtTokenService jwtTokenService,
                                  StringRedisTemplate stringRedisTemplate,
                                  GatewayAuthProperties properties) {
        this.jwtTokenService = jwtTokenService;
        this.stringRedisTemplate = stringRedisTemplate;
        this.properties = properties;
    }

    /** {@inheritDoc} */
    @Override
    public String createState(String redirectUri, String clientId, String deviceHash) {
        // 1. 签发 state JWT（含 redirectUri、clientId、deviceHash、nonce、stateId=jti）
        String state = jwtTokenService.generateStateToken(redirectUri, clientId, deviceHash);

        // 2. 解析 stateId，在 Redis 写入 pending 标记（TTL 与 state JWT 一致）
        JwtTokenService.StatePayload payload = jwtTokenService.parseStateToken(state);
        stringRedisTemplate.opsForValue().set(stateKey(payload.stateId()), "pending", properties.getJwt().getStateTokenTtl());
        return state;
    }

    /** {@inheritDoc} */
    @Override
    public void validateAndConsume(String state, String redirectUri, String clientId, String deviceHash) {
        // 1. 验签解析 state JWT，取出绑定参数
        JwtTokenService.StatePayload payload = jwtTokenService.parseStateToken(state);

        // ==================== 参数一致性校验（防 CSRF / 参数篡改）====================
        // 2. nonce 必须存在（增强随机性）
        if (!StringUtils.hasText(payload.nonce())) {
            throw new ClientException("oauth state nonce is missing");
        }
        // 3. 回调 redirect_uri 必须与生成 state 时一致
        if (!payload.redirectUri().equals(redirectUri)) {
            throw new ClientException("oauth state redirect uri mismatch");
        }
        // 4. clientId 必须与生成 state 时一致
        if (!payload.clientId().equals(clientId)) {
            throw new ClientException("oauth state client id mismatch");
        }
        // 5. 若 state 中记录了 deviceHash，须与当前请求一致
        if (StringUtils.hasText(payload.deviceHash()) && !payload.deviceHash().equals(deviceHash)) {
            throw new ClientException("oauth state device mismatch");
        }

        // 6. 原子消费 Redis pending：非 pending 或已用过则拒绝（防重放）
        String consumed = stringRedisTemplate.opsForValue().getAndDelete(stateKey(payload.stateId()));
        if (!"pending".equals(consumed)) {
            throw new ClientException("oauth state invalid or already consumed");
        }
    }

    /**
     * @param stateId JWT 中的 state jti
     * @return Redis 键，用于 pending 标记
     */
    private String stateKey(String stateId) {
        return "auth:oauth:state:" + stateId;
    }
}

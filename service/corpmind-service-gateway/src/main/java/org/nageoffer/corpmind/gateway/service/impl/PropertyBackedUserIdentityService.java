package org.nageoffer.corpmind.gateway.service.impl;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.nageoffer.corpmind.gateway.config.GatewayAuthProperties;
import org.nageoffer.corpmind.gateway.model.OAuthIdentity;
import org.nageoffer.corpmind.gateway.model.UserIdentity;
import org.nageoffer.corpmind.gateway.service.UserIdentityService;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * {@link UserIdentityService} 的配置白名单实现：内存用户表 + OAuth 绑定；令牌版本带 Redis 缓存。
 */
@Service
public class PropertyBackedUserIdentityService implements UserIdentityService {

    private static final Duration TOKEN_VERSION_CACHE_TTL = Duration.ofDays(30);

    private final Map<String, UserIdentity> usersByUsername;

    private final Map<String, UserIdentity> usersById;

    private final List<GatewayAuthProperties.OAuthBindingProperties> bindings;

    private final StringRedisTemplate stringRedisTemplate;

    /**
     * @param properties             白名单用户、OAuth 绑定等认证配置
     * @param stringRedisTemplate    用于缓存用户 tokenVersion
     */
    public PropertyBackedUserIdentityService(GatewayAuthProperties properties,
                                             StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
        // 启动时加载配置白名单用户与 OAuth 绑定表（内存索引，无自动注册）
        this.usersByUsername = properties.getWhitelistUsers().stream()
                .map(this::mapUser)
                .collect(Collectors.toUnmodifiableMap(UserIdentity::username, user -> user));
        this.usersById = usersByUsername.values().stream()
                .collect(Collectors.toMap(UserIdentity::userId, user -> user, (left, right) -> left, ConcurrentHashMap::new));
        this.bindings = List.copyOf(properties.getOauthBindings());
    }

    /** {@inheritDoc} */
    @Override
    public Optional<UserIdentity> findByUsername(String username) {
        if (!StringUtils.hasText(username)) {
            return Optional.empty();
        }
        return Optional.ofNullable(usersByUsername.get(username))
                .filter(UserIdentity::enabled);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<UserIdentity> findByUserId(String userId) {
        if (!StringUtils.hasText(userId)) {
            return Optional.empty();
        }
        return Optional.ofNullable(usersById.get(userId))
                .filter(UserIdentity::enabled);
    }

    /** {@inheritDoc} */
    @Override
    public Optional<UserIdentity> findByOAuthIdentity(OAuthIdentity identity) {
        if (identity == null) {
            return Optional.empty();
        }
        // 1. 优先按 unionid 匹配（多应用统一身份）；命中则映射到绑定用户名
        Optional<GatewayAuthProperties.OAuthBindingProperties> byUnionId = bindings.stream()
                .filter(GatewayAuthProperties.OAuthBindingProperties::isEnabled)
                .filter(binding -> binding.getProvider().equalsIgnoreCase(identity.provider()))
                .filter(binding -> StringUtils.hasText(identity.unionid()))
                .filter(binding -> identity.unionid().equals(binding.getUnionid()))
                .findFirst();
        if (byUnionId.isPresent()) {
            return findByUsername(byUnionId.get().getUsername());
        }
        // 2. 无 unionid 或未命中时，按 openid 匹配绑定
        return bindings.stream()
                .filter(GatewayAuthProperties.OAuthBindingProperties::isEnabled)
                .filter(binding -> binding.getProvider().equalsIgnoreCase(identity.provider()))
                .filter(binding -> StringUtils.hasText(binding.getOpenid()))
                .filter(binding -> binding.getOpenid().equals(identity.openid()))
                .findFirst()
                .flatMap(binding -> findByUsername(binding.getUsername()));
    }

    /** {@inheritDoc} */
    @Override
    public long resolveTokenVersion(String userId) {
        String cacheKey = tokenVersionKey(userId);
        // 1. 优先读 Redis 缓存（登录/刷新时会 cacheTokenVersion 写入）
        String cached = stringRedisTemplate.opsForValue().get(cacheKey);
        if (StringUtils.hasText(cached)) {
            return Long.parseLong(cached);
        }
        // 2. 缓存未命中则从配置用户表取 version 并回填缓存
        long version = findByUserId(userId).map(UserIdentity::tokenVersion).orElse(1L);
        stringRedisTemplate.opsForValue().set(cacheKey, Long.toString(version), TOKEN_VERSION_CACHE_TTL);
        return version;
    }

    /** {@inheritDoc} */
    @Override
    public void cacheTokenVersion(UserIdentity userIdentity) {
        stringRedisTemplate.opsForValue().set(
                tokenVersionKey(userIdentity.userId()),
                Long.toString(userIdentity.tokenVersion()),
                TOKEN_VERSION_CACHE_TTL
        );
    }

    /**
     * @param properties YAML/配置中的白名单用户条目
     * @return 领域 {@link UserIdentity}
     */
    private UserIdentity mapUser(GatewayAuthProperties.WhitelistUserProperties properties) {
        return UserIdentity.builder()
                .userId(properties.getUserId())
                .username(properties.getUsername())
                .displayName(properties.getDisplayName())
                .passwordHash(properties.getPasswordHash())
                .domainId(properties.getDomainId())
                .deptId(properties.getDeptId())
                .roleCodes(List.copyOf(properties.getRoleCodes()))
                .tokenVersion(properties.getTokenVersion())
                .enabled(properties.isEnabled())
                .build();
    }

    /**
     * @param userId 用户主键
     * @return Redis 中 tokenVersion 缓存键
     */
    private String tokenVersionKey(String userId) {
        return "auth:token-version:user:" + userId;
    }
}

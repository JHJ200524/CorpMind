package org.nageoffer.corpmind.gateway.service.impl;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.nageoffer.corpmind.gateway.config.GatewayAuthProperties;
import org.nageoffer.corpmind.gateway.core.UserInfoConstant;
import org.nageoffer.corpmind.gateway.model.GatewayUserPrincipal;
import org.nageoffer.corpmind.gateway.service.JwtTokenService;
import org.nageoffer.corpmind.convention.exception.ClientException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * JWT 令牌服务实现类
 * 功能：基于 JJWT 实现 HS256 对称加密算法
 * 包含两大核心能力：
 * 1. 生成/解析用户访问令牌（accessToken）→ 用于网关登录鉴权
 * 2. 生成/解析 OAuth 第三方登录 state 令牌 → 用于微信登录防 CSRF 攻击
 *
 * @author 系统生成
 */
@Service
public class JwtTokenServiceImpl implements JwtTokenService {

    /**
     * 网关认证配置类
     * 包含：JWT 签发者、受众、过期时间、密钥等配置
     */
    private final GatewayAuthProperties properties;

    /**
     * JWT 签名密钥
     * 用于 Token 签名和验签，保证 Token 不被篡改
     */
    private final SecretKey secretKey;

    /**
     * 构造函数注入配置和密钥
     * @param properties 认证相关配置
     * @param gatewayJwtSecretKey JWT 签名密钥（由配置类自动构建）
     */
    public JwtTokenServiceImpl(GatewayAuthProperties properties, SecretKey gatewayJwtSecretKey) {
        this.properties = properties;
        this.secretKey = gatewayJwtSecretKey;
    }

    /**
     * 生成用户访问令牌（accessToken）
     * 把 GatewayUserPrincipal 用户信息全部写入 JWT 载荷
     * @param principal 用户登录主体信息
     * @return 签名后的 JWT 字符串
     */
    @Override
    public String generateAccessToken(GatewayUserPrincipal principal) {
        // 当前时间
        Instant now = Instant.now();
        // 过期时间 = 当前时间 + 配置的 Token 有效期
        Instant expiresAt = now.plus(properties.getJwt().getAccessTokenTtl());

        // 构建 JWT
        var builder = Jwts.builder()
                // 签发者（iss）
                .issuer(properties.getJwt().getIssuer())
                // 受众（aud）
                .audience().add(properties.getJwt().getAudience()).and()
                // 主题：用户ID（sub）
                .subject(principal.userId())
                // JWT 唯一标识（jti）
                .id(UUID.randomUUID().toString())
                // 签发时间
                .issuedAt(Date.from(now))
                // 过期时间
                .expiration(Date.from(expiresAt))
                // ========== 自定义载荷：用户信息 ==========
                .claim(UserInfoConstant.USERNAME, principal.username())
                .claim(UserInfoConstant.DISPLAY_NAME, principal.displayName())
                .claim(UserInfoConstant.USER_DOMAIN_ID, principal.domainId())
                .claim(UserInfoConstant.USER_DEPARTMENT_ID, principal.deptId())
                .claim(UserInfoConstant.USER_ROLE, principal.roleCodes())
                .claim(UserInfoConstant.TOKEN_VERSION, principal.tokenVersion());

        // 有请求ID时才写入，避免空值
        if (StringUtils.hasText(principal.requestId())) {
            builder.claim(UserInfoConstant.REQUEST_ID, principal.requestId());
        }

        // 使用密钥签名并生成最终 Token
        return builder.signWith(secretKey).compact();
    }

    /**
     * 解析访问令牌，还原为用户主体信息
     * 会校验：签名、签发者、受众、过期时间
     * @param token JWT 字符串
     * @return GatewayUserPrincipal 网关用户对象
     */
    @Override
    public GatewayUserPrincipal parseAccessToken(String token) {
        // 统一解析并验签
        Claims claims = parseClaims(token);

        // 校验受众是否合法（防止跨系统 Token 滥用）
        if (claims.getAudience() == null || !claims.getAudience().contains(properties.getJwt().getAudience())) {
            throw new ClientException("invalid access token audience");
        }

        // 从载荷中取出角色列表
        List<String> roles = claims.get(UserInfoConstant.USER_ROLE, List.class);

        // 安全处理 Token 版本号（兼容数字/字符串类型）
        Object tokenVersionObj = claims.get(UserInfoConstant.TOKEN_VERSION);
        long tokenVersion = tokenVersionObj instanceof Number number ? number.longValue() : Long.parseLong(String.valueOf(tokenVersionObj));

        // 构建用户主体并返回
        return GatewayUserPrincipal.builder()
                .userId(claims.getSubject())
                .username(claims.get(UserInfoConstant.USERNAME, String.class))
                .displayName(claims.get(UserInfoConstant.DISPLAY_NAME, String.class))
                .domainId(claims.get(UserInfoConstant.USER_DOMAIN_ID, String.class))
                .deptId(claims.get(UserInfoConstant.USER_DEPARTMENT_ID, String.class))
                // 角色为空时给空列表，避免 NPE
                .roleCodes(roles == null ? List.of() : List.copyOf(roles))
                .tokenVersion(tokenVersion)
                .requestId(claims.get(UserInfoConstant.REQUEST_ID, String.class))
                .jti(claims.getId())
                .build();
    }

    /**
     * 获取 Token 剩余有效时间（秒）
     * 用于前端刷新 Token 策略
     * @param token JWT
     * @return 剩余秒数（最低返回 1）
     */
    @Override
    public long getRemainingLifetimeSeconds(String token) {
        Claims claims = parseClaims(token);
        // 计算过期时间 - 当前时间
        long seconds = (claims.getExpiration().toInstant().toEpochMilli() - System.currentTimeMillis()) / 1000;
        // 保证最小返回 1 秒，避免负数
        return Math.max(1L, seconds);
    }

    /**
     * 生成微信 OAuth 登录用的 state Token
     * 作用：防止 CSRF 攻击、传递回调所需参数
     * @param redirectUri 回调地址
     * @param clientId 客户端ID
     * @param deviceHash 设备标识
     * @return state JWT
     */
    @Override
    public String generateStateToken(String redirectUri, String clientId, String deviceHash) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(properties.getJwt().getStateTokenTtl());

        return Jwts.builder()
                .issuer(properties.getJwt().getIssuer())
                // 固定受众：wechat-state
                .audience().add("wechat-state").and()
                .subject("oauth-state")
                .id(UUID.randomUUID().toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                // 随机值，加强安全性
                .claim("nonce", UUID.randomUUID().toString().replace("-", ""))
                // 自定义参数
                .claim("redirectUri", redirectUri)
                .claim("clientId", clientId)
                .claim("deviceHash", deviceHash)
                .signWith(secretKey)
                .compact();
    }

    /**
     * 解析微信 OAuth state Token
     * 校验签名、受众、参数完整性
     * @param token state token
     * @return 解析后的 state 载荷
     */
    @Override
    public StatePayload parseStateToken(String token) {
        Claims claims = parseClaims(token);

        // 校验受众必须是 wechat-state
        if (claims.getAudience() == null || !claims.getAudience().contains("wechat-state")) {
            throw new ClientException("invalid oauth state audience");
        }

        // 取出必要参数
        String nonce = claims.get("nonce", String.class);
        String redirectUri = claims.get("redirectUri", String.class);
        String clientId = claims.get("clientId", String.class);

        // 校验必填字段不能为空
        if (!StringUtils.hasText(nonce) || !StringUtils.hasText(redirectUri) || !StringUtils.hasText(clientId)) {
            throw new ClientException("oauth state payload is incomplete");
        }

        return new StatePayload(
                claims.getId(),
                nonce,
                redirectUri,
                clientId,
                claims.get("deviceHash", String.class)
        );
    }

    /**
     * 【核心通用方法】解析并验签 JWT
     * 校验：签名正确性、签发者合法性、是否过期
     * @param token JWT 字符串
     * @return 载荷 Claims
     */
    private Claims parseClaims(String token) {
        try {
            return Jwts.parser()
                    // 验签密钥
                    .verifyWith(secretKey)
                    // 校验签发者必须和配置一致
                    .requireIssuer(properties.getJwt().getIssuer())
                    .build()
                    // 解析签名后的 Token
                    .parseSignedClaims(token)
                    // 获取载荷
                    .getPayload();
        } catch (JwtException exception) {
            // 所有 JWT 异常统一包装为客户端异常（过期、篡改、格式错误等）
            throw new ClientException("invalid token: " + exception.getMessage());
        }
    }
}
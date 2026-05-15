package org.nageoffer.corpmind.gateway.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * 网关认证授权核心配置类
 * 对应配置文件前缀：corpmind.gateway.auth
 * 包含：JWT、刷新令牌、路由权限、OAuth、白名单用户、第三方绑定等全量配置
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "corpmind.gateway.auth")
public class GatewayAuthProperties {

    /**
     * JWT 令牌配置（签发、验签、过期时间）
     */
    private JwtProperties jwt = new JwtProperties();

    /**
     * 刷新令牌配置（用于无感刷新 AccessToken）
     */
    private RefreshTokenProperties refreshToken = new RefreshTokenProperties();

    /**
     * 路由权限配置（接口权限规则、缓存、广播通道）
     */
    private RoutePermissionProperties routePermissions = new RoutePermissionProperties();

    /**
     * OAuth 第三方登录配置（微信、支付宝等）
     */
    private OAuthProperties oauth = new OAuthProperties();

    /**
     * 白名单用户（内置超管/测试账号，无需走数据库登录）
     */
    private List<WhitelistUserProperties> whitelistUsers = new ArrayList<>();

    /**
     * OAuth 账号与系统账号绑定关系配置
     */
    private List<OAuthBindingProperties> oauthBindings = new ArrayList<>();

    // -------------------------------------------------------------------------
    // JWT 配置
    // -------------------------------------------------------------------------
    @Getter
    @Setter
    public static class JwtProperties {
        /** JWT 签发者（iss），用于验签 */
        private String issuer;

        /** JWT 受众（aud），用于验签 */
        private String audience;

        /** JWT 对称加密密钥（HS256） */
        private String secret;

        /** 访问令牌有效期，默认 15 分钟 */
        private Duration accessTokenTtl = Duration.ofMinutes(15);

        /** OAuth state 令牌有效期，默认 5 分钟 */
        private Duration stateTokenTtl = Duration.ofMinutes(5);
    }

    // -------------------------------------------------------------------------
    // 刷新令牌配置
    // -------------------------------------------------------------------------
    @Getter
    @Setter
    public static class RefreshTokenProperties {
        /** 刷新令牌有效期，默认 14 天 */
        private Duration ttl = Duration.ofDays(14);
    }

    // -------------------------------------------------------------------------
    // 路由权限配置
    // -------------------------------------------------------------------------
    @Getter
    @Setter
    public static class RoutePermissionProperties {
        /** 路由权限缓存有效期，默认 10 分钟 */
        private Duration cacheTtl = Duration.ofMinutes(10);

        /** Redis 发布订阅通道，用于权限变更后主动失效缓存 */
        private String redisChannel = "auth:route-permissions:invalidate";

        /** 路由权限规则列表 */
        private List<RoutePermissionRuleProperties> rules = new ArrayList<>();
    }

    // -------------------------------------------------------------------------
    // 路由权限规则
    // -------------------------------------------------------------------------
    @Getter
    @Setter
    public static class RoutePermissionRuleProperties {
        /** 规则唯一标识 */
        private String id;

        /** 路径匹配表达式，如 /api/v1/user/**  */
        private String pathPattern;

        /** 允许的 HTTP 方法：GET/POST/PUT/DELETE 等 */
        private List<String> methods = new ArrayList<>();

        /** 允许访问的角色列表，满足任意一个即可访问 */
        private List<String> anyRole = new ArrayList<>();
    }

    // -------------------------------------------------------------------------
    // OAuth 登录配置
    // -------------------------------------------------------------------------
    @Getter
    @Setter
    public static class OAuthProperties {
        /** 微信登录配置 */
        private WechatProperties wechat = new WechatProperties();
    }

    // -------------------------------------------------------------------------
    // 微信 OAuth 配置
    // -------------------------------------------------------------------------
    @Getter
    @Setter
    public static class WechatProperties {
        /** 微信开放平台 AppId */
        private String appId;

        /** 微信开放平台 AppSecret */
        private String appSecret;

        /** 微信授权页面地址 */
        private String authorizeUrl;

        /** 获取微信 AccessToken 地址 */
        private String accessTokenUrl;

        /** 获取微信用户信息地址 */
        private String userInfoUrl;

        /** 微信授权回调地址 */
        private String redirectUri;

        /** 授权作用域，默认 snsapi_userinfo 获取用户信息 */
        private String scope = "snsapi_userinfo";

        /** 是否必须获取 unionid */
        private boolean requireUnionid = true;

        /** 回调 IP 白名单，增强安全性 */
        private List<String> callbackIpWhitelist = new ArrayList<>();
    }

    // -------------------------------------------------------------------------
    // 白名单用户（内置账号）
    // -------------------------------------------------------------------------
    @Getter
    @Setter
    public static class WhitelistUserProperties {
        /** 用户ID */
        private String userId;

        /** 登录账号 */
        private String username;

        /** 显示名称 */
        private String displayName;

        /** 密码哈希值 */
        private String passwordHash;

        /** 租户ID */
        private String domainId;

        /** 部门ID */
        private String deptId;

        /** 角色列表 */
        private List<String> roleCodes = new ArrayList<>();

        /** Token 版本号，用于强制下线 */
        private long tokenVersion = 1L;

        /** 是否启用 */
        private boolean enabled = true;
    }

    // -------------------------------------------------------------------------
    // OAuth 账号绑定配置
    // -------------------------------------------------------------------------
    @Getter
    @Setter
    public static class OAuthBindingProperties {
        /** 第三方平台标识：wechat / alipay 等 */
        private String provider;

        /** 系统内部用户名 */
        private String username;

        /** 微信 unionid */
        private String unionid;

        /** 微信 openid */
        private String openid;

        /** 是否启用绑定关系 */
        private boolean enabled = true;
    }
}
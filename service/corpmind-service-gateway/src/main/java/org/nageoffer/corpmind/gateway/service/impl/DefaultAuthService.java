package org.nageoffer.corpmind.gateway.service.impl;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.nageoffer.corpmind.gateway.config.GatewayAuthProperties;
import org.nageoffer.corpmind.gateway.core.AuthGrantType;
import org.nageoffer.corpmind.gateway.model.AuthTokens;
import org.nageoffer.corpmind.gateway.model.GatewayUserPrincipal;
import org.nageoffer.corpmind.gateway.model.OAuthIdentity;
import org.nageoffer.corpmind.gateway.model.UserIdentity;
import org.nageoffer.corpmind.gateway.model.request.AuthLoginRequest;
import org.nageoffer.corpmind.gateway.model.request.AuthLogoutRequest;
import org.nageoffer.corpmind.gateway.model.request.AuthRefreshRequest;
import org.nageoffer.corpmind.gateway.model.response.WechatAuthorizeUrlResponse;
import org.nageoffer.corpmind.gateway.service.AuthService;
import org.nageoffer.corpmind.gateway.service.JwtTokenService;
import org.nageoffer.corpmind.gateway.service.RefreshTokenService;
import org.nageoffer.corpmind.gateway.service.StateTokenService;
import org.nageoffer.corpmind.gateway.service.UserIdentityService;
import org.nageoffer.corpmind.gateway.service.WechatOAuthService;
import org.nageoffer.corpmind.convention.exception.ClientException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Mono;

/**
 * {@link AuthService} 默认实现：密码与微信 OAuth 登录、令牌刷新与登出、解析当前用户及构造微信授权 URL。
 */
@Service
public class DefaultAuthService implements AuthService {

    private final PasswordEncoder passwordEncoder;

    private final UserIdentityService userIdentityService;

    private final JwtTokenService jwtTokenService;

    private final RefreshTokenService refreshTokenService;

    private final StateTokenService stateTokenService;

    private final WechatOAuthService wechatOAuthService;

    private final GatewayAuthProperties properties;

    /**
     * @param passwordEncoder        密码编码器，用于校验密码登录
     * @param userIdentityService    用户目录与令牌版本解析/缓存
     * @param jwtTokenService        访问令牌与 state JWT 服务
     * @param refreshTokenService    刷新令牌家族与访问令牌黑名单
     * @param stateTokenService      OAuth state 生成与一次性消费
     * @param wechatOAuthService     微信 code 换 openid/unionid
     * @param properties             网关认证相关配置（TTL、微信端点等）
     */
    public DefaultAuthService(PasswordEncoder passwordEncoder,
                              UserIdentityService userIdentityService,
                              JwtTokenService jwtTokenService,
                              RefreshTokenService refreshTokenService,
                              StateTokenService stateTokenService,
                              WechatOAuthService wechatOAuthService,
                              GatewayAuthProperties properties) {
        this.passwordEncoder = passwordEncoder;
        this.userIdentityService = userIdentityService;
        this.jwtTokenService = jwtTokenService;
        this.refreshTokenService = refreshTokenService;
        this.stateTokenService = stateTokenService;
        this.wechatOAuthService = wechatOAuthService;
        this.properties = properties;
    }

    /** {@inheritDoc} */
    @Override
    public Mono<AuthTokens> login(AuthLoginRequest request) {
        // 1. 解析 grant_type，路由到密码登录或微信 OAuth 登录
        AuthGrantType grantType = parseGrantType(request.getGrantType());
        return switch (grantType) {
            case PASSWORD -> Mono.just(loginByPassword(request));
            case WECHAT_OAUTH -> loginByWechatOAuth(request);
        };
    }

    /** {@inheritDoc} */
    @Override
    public Mono<AuthTokens> refresh(AuthRefreshRequest request) {
        // 1. 根据 Refresh Token 加载 Redis 中的家族元数据，并校验摘要
        var refreshRecord = refreshTokenService.findByRefreshToken(request.getRefreshToken());

        // 2. 按 userId 查白名单用户；用户不存在则拒绝刷新
        UserIdentity userIdentity = userIdentityService.findByUserId(refreshRecord.userId())
                .orElseThrow(() -> new ClientException("refresh user not found"));

        // ==================== 令牌版本与家族安全 ====================
        // 3. 对比 RT 内嵌版本与当前有效版本（登出/改密会 bump version）
        long currentTokenVersion = userIdentityService.resolveTokenVersion(userIdentity.userId());
        if (refreshRecord.tokenVersion() != currentTokenVersion) {
            refreshTokenService.revokeFamilyByRefreshToken(request.getRefreshToken(), "token-version-mismatch");
            throw new ClientException("refresh token version mismatch");
        }

        // 4. 刷新成功后回写 tokenVersion 缓存，保证后续 AT 校验一致
        userIdentityService.cacheTokenVersion(userIdentity);

        // 5. 签发新 Access Token，并解析 jti 绑定到主体
        GatewayUserPrincipal refreshedPrincipal = principalOf(userIdentity, UUID.randomUUID().toString());
        String accessToken = jwtTokenService.generateAccessToken(refreshedPrincipal);
        GatewayUserPrincipal accessPrincipal = jwtTokenService.parseAccessToken(accessToken);
        GatewayUserPrincipal principalWithJti = principalOf(userIdentity, refreshedPrincipal.requestId(), accessPrincipal.jti());

        // 6. 旋转 Refresh Token（Lua 预留防重放；clientId/deviceHash 不一致则整族吊销）
        String refreshToken = refreshTokenService.rotateToken(
                request.getRefreshToken(),
                normalizeClientId(request.getClientId()),
                normalizeDeviceHash(request.getDeviceHash()),
                principalWithJti
        );
        return Mono.just(AuthTokens.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .expiresInSeconds(properties.getJwt().getAccessTokenTtl().toSeconds())
                .user(principalWithJti)
                .build());
    }

    /** {@inheritDoc} */
    @Override
    public Mono<Void> logout(String currentAccessToken, AuthLogoutRequest request) {
        // 1. 解析当前 AT，得到 jti 与用户身份（无效 AT 直接失败）
        GatewayUserPrincipal principal = parseCurrentUserOrNull(currentAccessToken);

        // 2. 将 jti 写入黑名单，TTL 与 AT 剩余有效期对齐（登出后旧 AT 立即失效）
        long ttlSeconds = jwtTokenService.getRemainingLifetimeSeconds(currentAccessToken);
        refreshTokenService.blacklistAccessToken(principal.jti(), ttlSeconds);

        // 3. 若携带 RT，吊销整个 Refresh 家族，防止继续刷新
        if (StringUtils.hasText(request.getRefreshToken())) {
            refreshTokenService.revokeFamilyByRefreshToken(request.getRefreshToken(), "logout");
        }
        return Mono.empty();
    }

    /** {@inheritDoc} */
    @Override
    public Mono<WechatAuthorizeUrlResponse> buildWechatAuthorizeUrl(String redirectUri, String clientId, String deviceHash) {
        // 1. 确定回调 redirect_uri（请求优先，否则用配置默认）
        String finalRedirect = StringUtils.hasText(redirectUri) ? redirectUri : properties.getOauth().getWechat().getRedirectUri();

        // 2. 生成带签名的 state，并在 Redis 登记 pending（供回调时一次性消费）
        String state = stateTokenService.createState(finalRedirect, normalizeClientId(clientId), normalizeDeviceHash(deviceHash));

        // 3. 拼装微信网页授权 URL（appid、scope、state、编码后的 redirect_uri）
        String authorizeUrl = properties.getOauth().getWechat().getAuthorizeUrl()
                + "?appid=" + properties.getOauth().getWechat().getAppId()
                + "&redirect_uri=" + java.net.URLEncoder.encode(finalRedirect, java.nio.charset.StandardCharsets.UTF_8)
                + "&response_type=code"
                + "&scope=" + properties.getOauth().getWechat().getScope()
                + "&state=" + state
                + "#wechat_redirect";
        return Mono.just(WechatAuthorizeUrlResponse.builder()
                .authorizeUrl(authorizeUrl)
                .state(state)
                .expiresIn(properties.getJwt().getStateTokenTtl().toSeconds())
                .build());
    }

    /** {@inheritDoc} */
    @Override
    public GatewayUserPrincipal parseCurrentUser(String accessToken) {
        // 1. 验签并解析 JWT，还原用户、租户、角色、tokenVersion、jti
        GatewayUserPrincipal principal = jwtTokenService.parseAccessToken(accessToken);

        // 2. 校验 AT 内 tokenVersion 与 Redis/配置中的当前版本一致（全局失效）
        long currentTokenVersion = userIdentityService.resolveTokenVersion(principal.userId());
        if (principal.tokenVersion() != currentTokenVersion) {
            throw new ClientException("access token version mismatch");
        }

        // 3. 校验 jti 未在登出黑名单中
        if (refreshTokenService.isBlacklisted(principal.jti())) {
            throw new ClientException("access token has been revoked");
        }
        return principal;
    }

    /**
     * 用户名密码登录：校验凭据、缓存令牌版本、签发 AT 与根 RT。
     *
     * @param request 登录请求（用户名、密码、clientId、deviceHash）
     * @return 双令牌及用户信息
     */
    private AuthTokens loginByPassword(AuthLoginRequest request) {
        // 1. 必填参数校验：用户名、密码不能为空
        if (!StringUtils.hasText(request.getUsername()) || !StringUtils.hasText(request.getPassword())) {
            throw new ClientException("username and password are required");
        }

        // 2. 白名单用户查找：仅配置内且 enabled 的用户可登录
        UserIdentity userIdentity = userIdentityService.findByUsername(request.getUsername())
                .orElseThrow(() -> new ClientException("user not found or disabled"));

        // 3. BCrypt 校验密码，失败统一提示（避免用户名枚举）
        if (!passwordEncoder.matches(request.getPassword(), userIdentity.passwordHash())) {
            throw new ClientException("invalid username or password");
        }

        // 4. 缓存用户令牌版本号（用于令牌主动失效、登出、改密后校验）
        userIdentityService.cacheTokenVersion(userIdentity);

        // 5. 构建网关用户主体（含 userId、租户、部门、角色、requestId）
        GatewayUserPrincipal principal = principalOf(userIdentity, UUID.randomUUID().toString());

        // 6. 生成 JWT Access Token（无状态、本地验签）
        String accessToken = jwtTokenService.generateAccessToken(principal);

        // 7. 解析 AT 获取 jti，用于绑定 Refresh Token 与黑名单
        GatewayUserPrincipal parsed = jwtTokenService.parseAccessToken(accessToken);
        GatewayUserPrincipal principalWithJti = principalOf(userIdentity, principal.requestId(), parsed.jti());

        // ==================== 签发刷新令牌 ====================
        // 8. 签发 Refresh Token 家族根令牌（绑定 clientId + 设备指纹）
        String refreshToken = refreshTokenService.issueRootToken(principalWithJti, normalizeClientId(request.getClientId()), normalizeDeviceHash(request.getDeviceHash()));

        // 9. 组装并返回双令牌对象
        return AuthTokens.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .expiresInSeconds(properties.getJwt().getAccessTokenTtl().toSeconds())
                .user(principalWithJti)
                .build();
    }

    /**
     * 微信 OAuth 授权登录：校验 code/state、消费 state、换微信身份、匹配白名单用户并签发 AT+根 RT。
     *
     * @param request 须含 {@code code}、{@code state}，以及 clientId、deviceHash、redirectUri 等
     * @return 异步 {@link AuthTokens}；参数或安全校验失败时返回错误 Mono
     */
    private Mono<AuthTokens> loginByWechatOAuth(AuthLoginRequest request) {
        // 1. 必填参数校验：微信授权码code + 防重放参数state 不能为空
        if (!StringUtils.hasText(request.getCode()) || !StringUtils.hasText(request.getState())) {
            return Mono.error(new ClientException("code and state are required"));
        }

        // 2. 标准化客户端ID、设备指纹（统一格式，避免非法字符）
        String clientId = normalizeClientId(request.getClientId());
        String deviceHash = normalizeDeviceHash(request.getDeviceHash());

        // 3. 重定向URI处理：优先使用请求传入的，无则读取配置文件默认值（微信回调地址校验）
        String redirectUri = StringUtils.hasText(request.getRedirectUri())
                ? request.getRedirectUri()
                : properties.getOauth().getWechat().getRedirectUri();

        // ==================== 核心安全校验 ====================
        // 4. 校验并消费state：验证签名、有效期、未消费、redirectUri/clientId一致，验证后立即失效（防重放攻击）
        stateTokenService.validateAndConsume(request.getState(), redirectUri, clientId, deviceHash);

        // 5. 调用微信接口，兑换code获取用户身份(openid/unionid)，code强制单次消费
        return wechatOAuthService.exchangeCode(request.getCode())
                .map(identity -> {
                    // 6. 多应用场景强制校验unionid：配置开启则必须获取unionid，否则拒绝登录（方案核心规则）
                    if (properties.getOauth().getWechat().isRequireUnionid() && !StringUtils.hasText(identity.unionid())) {
                        throw new ClientException("unionid is required for multi-app identity mapping");
                    }

                    // 7. 根据微信身份查询系统白名单用户：仅允许白名单用户登录，不自动注册新用户
                    UserIdentity userIdentity = userIdentityService.findByOAuthIdentity(identity)
                            .orElseThrow(() -> new ClientException("oauth user is not in whitelist"));

                    // 8. 缓存用户令牌版本号（用于令牌主动失效、登出、改密后校验）
                    userIdentityService.cacheTokenVersion(userIdentity);

                    // 9. 构建网关用户主体信息（包含用户ID、租户、部门、角色、请求ID）
                    GatewayUserPrincipal principal = principalOf(userIdentity, UUID.randomUUID().toString());

                    // 10. 生成JWT AccessToken（无状态、本地验签）
                    String accessToken = jwtTokenService.generateAccessToken(principal);

                    // 11. 解析AccessToken，获取唯一标识jti（用于绑定RefreshToken、黑名单控制）
                    GatewayUserPrincipal parsed = jwtTokenService.parseAccessToken(accessToken);

                    // 12. 重新构建包含jti的用户主体（jti是AT与RT关联的核心标识）
                    GatewayUserPrincipal principalWithJti = principalOf(userIdentity, principal.requestId(), parsed.jti());

                    // ==================== 签发刷新令牌 ====================
                    // 13. 签发Refresh Token家族【根令牌】（首次登录生成，绑定clientId+设备指纹，开启家族防盗用）
                    String refreshToken = refreshTokenService.issueRootToken(principalWithJti, clientId, deviceHash);

                    // 14. 组装并返回双令牌对象
                    return AuthTokens.builder()
                            .accessToken(accessToken)
                            .refreshToken(refreshToken)
                            .expiresInSeconds(properties.getJwt().getAccessTokenTtl().toSeconds())
                            .user(principalWithJti)
                            .build();
                });
    }

    /**
     * @param grantType 原始 grant_type 字符串（如 password、wechat_oauth）
     * @return 枚举化的授权类型
     */
    private AuthGrantType parseGrantType(String grantType) {
        if (!StringUtils.hasText(grantType)) {
            throw new ClientException("grant_type is required");
        }
        return switch (grantType.toLowerCase()) {
            case "password" -> AuthGrantType.PASSWORD;
            case "wechat_oauth" -> AuthGrantType.WECHAT_OAUTH;
            default -> throw new ClientException("unsupported grant_type: " + grantType);
        };
    }

    /**
     * @param accessToken 访问令牌原文
     * @return 解析后的 {@link GatewayUserPrincipal}
     */
    private GatewayUserPrincipal parseCurrentUserOrNull(String accessToken) {
        if (!StringUtils.hasText(accessToken)) {
            throw new ClientException("missing bearer token");
        }
        return parseCurrentUser(accessToken);
    }

    /**
     * @param userIdentity 用户目录实体
     * @param requestId    本次请求关联 ID
     * @return 不含 jti 的主体（签发前占位）
     */
    private GatewayUserPrincipal principalOf(UserIdentity userIdentity, String requestId) {
        return principalOf(userIdentity, requestId, null);
    }

    /**
     * @param userIdentity 用户目录实体
     * @param requestId    请求关联 ID
     * @param jti          访问令牌 jti；可为 {@code null} 表示尚未签发 AT
     * @return 构建好的 {@link GatewayUserPrincipal}
     */
    private GatewayUserPrincipal principalOf(UserIdentity userIdentity, String requestId, String jti) {
        return GatewayUserPrincipal.builder()
                .userId(userIdentity.userId())
                .username(userIdentity.username())
                .displayName(userIdentity.displayName())
                .domainId(userIdentity.domainId())
                .deptId(userIdentity.deptId())
                .roleCodes(List.copyOf(userIdentity.roleCodes()))
                .tokenVersion(userIdentity.tokenVersion())
                .requestId(requestId)
                .jti(jti)
                .build();
    }

    /**
     * @param clientId 客户端标识；空则回落为 {@code web}
     * @return 规范化后的 clientId
     */
    private String normalizeClientId(String clientId) {
        return StringUtils.hasText(clientId) ? clientId : "web";
    }

    /**
     * @param deviceHash 设备指纹；空则回落为 {@code browser}
     * @return 规范化后的设备指纹
     */
    private String normalizeDeviceHash(String deviceHash) {
        return StringUtils.hasText(deviceHash) ? deviceHash : "browser";
    }
}

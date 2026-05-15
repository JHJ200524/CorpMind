package org.nageoffer.corpmind.gateway.controller;

import jakarta.validation.Valid;
import org.nageoffer.corpmind.convention.result.Result;
import org.nageoffer.corpmind.gateway.model.AuthTokens;
import org.nageoffer.corpmind.gateway.model.GatewayUserPrincipal;
import org.nageoffer.corpmind.gateway.model.request.AuthLoginRequest;
import org.nageoffer.corpmind.gateway.model.request.AuthLogoutRequest;
import org.nageoffer.corpmind.gateway.model.request.AuthRefreshRequest;
import org.nageoffer.corpmind.gateway.model.response.AuthTokenResponse;
import org.nageoffer.corpmind.gateway.model.response.UserProfileResponse;
import org.nageoffer.corpmind.gateway.model.response.WechatAuthorizeUrlResponse;
import org.nageoffer.corpmind.gateway.security.WechatCallbackRequestValidator;
import org.nageoffer.corpmind.gateway.service.AuthService;
import org.nageoffer.corpmind.gateway.support.ApiResults;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/**
 * 网关认证 HTTP 入口：登录、刷新、登出、当前用户、微信 OAuth 授权 URL 与回调。
 * 业务逻辑委托 {@link AuthService}；回调路径额外做来源 IP 校验。
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    private final WechatCallbackRequestValidator wechatCallbackRequestValidator;

    public AuthController(AuthService authService,
                          WechatCallbackRequestValidator wechatCallbackRequestValidator) {
        this.authService = authService;
        this.wechatCallbackRequestValidator = wechatCallbackRequestValidator;
    }

    /**
     * 统一登录：grant_type=password 或 wechat_oauth，返回 AT+RT。
     */
    @PostMapping("/login")
    public Mono<Result<AuthTokenResponse>> login(@Valid @RequestBody AuthLoginRequest request) {
        return authService.login(request).map(tokens -> ApiResults.success(toResponse(tokens)));
    }

    /**
     * 使用 Refresh Token 旋转家族并签发新 AT。
     */
    @PostMapping("/refresh")
    public Mono<Result<AuthTokenResponse>> refresh(@Valid @RequestBody AuthRefreshRequest request) {
        return authService.refresh(request).map(tokens -> ApiResults.success(toResponse(tokens)));
    }

    /**
     * 登出：将当前 AT 的 jti 拉黑，可选吊销 RT 家族。
     */
    @PostMapping("/logout")
    public Mono<Result<Void>> logout(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
                                     @RequestBody(required = false) AuthLogoutRequest request) {
        AuthLogoutRequest logoutRequest = request == null ? new AuthLogoutRequest() : request;
        return authService.logout(bearerToken(authorization), logoutRequest)
                .thenReturn(ApiResults.success());
    }

    /**
     * 当前登录用户资料（依赖 {@link JwtAuthenticationWebFilter} 注入的 Security 上下文）。
     */
    @GetMapping("/me")
    public Result<UserProfileResponse> me(Authentication authentication) {
        GatewayUserPrincipal principal = (GatewayUserPrincipal) authentication.getPrincipal();
        return ApiResults.success(toUser(principal));
    }

    /**
     * 生成微信授权跳转 URL 与 state（前端引导用户打开微信授权页）。
     */
    @GetMapping("/oauth/wechat/authorize-url")
    public Mono<Result<WechatAuthorizeUrlResponse>> authorizeUrl(@RequestParam("redirect_uri") String redirectUri,
                                                                 @RequestParam(value = "client_id", required = false) String clientId,
                                                                 @RequestParam(value = "device_hash", required = false) String deviceHash) {
        return authService.buildWechatAuthorizeUrl(redirectUri, clientId, deviceHash)
                .map(ApiResults::success);
    }

    /**
     * 微信 OAuth 浏览器回调：校验来源 IP → 组装 wechat_oauth 登录请求 → 与 POST /login 相同签发令牌。
     */
    @GetMapping("/oauth/wechat/callback")
    public Mono<Result<AuthTokenResponse>> callback(ServerHttpRequest serverHttpRequest,
                                                    @RequestParam("code") String code,
                                                    @RequestParam("state") String state,
                                                    @RequestParam(value = "redirect_uri", required = false) String redirectUri,
                                                    @RequestParam(value = "client_id", required = false) String clientId,
                                                    @RequestParam(value = "device_hash", required = false) String deviceHash) {
        // 1. 可选：校验回调请求来源 IP 是否在白名单（防伪造回调）
        wechatCallbackRequestValidator.validate(serverHttpRequest);

        // 2. 将 query 参数转为内部登录 DTO，走统一 login 流程
        AuthLoginRequest request = new AuthLoginRequest();
        request.setGrantType("wechat_oauth");
        request.setCode(code);
        request.setState(state);
        request.setRedirectUri(redirectUri);
        request.setClientId(clientId);
        request.setDeviceHash(deviceHash);
        return authService.login(request).map(tokens -> ApiResults.success(toResponse(tokens)));
    }

    private String bearerToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            return null;
        }
        return authorization.substring(7).trim();
    }

    private AuthTokenResponse toResponse(AuthTokens tokens) {
        return AuthTokenResponse.builder()
                .accessToken(tokens.accessToken())
                .refreshToken(tokens.refreshToken())
                .tokenType("Bearer")
                .expiresIn(tokens.expiresInSeconds())
                .user(toUser(tokens.user()))
                .build();
    }

    private UserProfileResponse toUser(GatewayUserPrincipal principal) {
        return UserProfileResponse.builder()
                .id(principal.userId())
                .username(principal.username())
                .displayName(principal.displayName())
                .domainId(principal.domainId())
                .deptId(principal.deptId())
                .roleCodes(principal.roleCodes())
                .tokenVersion(principal.tokenVersion())
                .build();
    }
}

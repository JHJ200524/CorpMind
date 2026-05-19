package org.nageoffer.corpmind.auth.interfaces.rest;

import jakarta.validation.Valid;
import org.nageoffer.corpmind.auth.application.command.LoginCommand;
import org.nageoffer.corpmind.auth.application.command.LogoutCommand;
import org.nageoffer.corpmind.auth.application.command.RefreshCommand;
import org.nageoffer.corpmind.auth.application.dto.AuthTokenResult;
import org.nageoffer.corpmind.auth.application.dto.UserProfileResult;
import org.nageoffer.corpmind.auth.application.service.AuthApplicationService;
import org.nageoffer.corpmind.auth.domain.error.AuthErrorCode;
import org.nageoffer.corpmind.auth.interfaces.rest.request.AuthLoginRequest;
import org.nageoffer.corpmind.auth.interfaces.rest.request.AuthLogoutRequest;
import org.nageoffer.corpmind.auth.interfaces.rest.request.AuthRefreshRequest;
import org.nageoffer.corpmind.convention.exception.ClientException;
import org.nageoffer.corpmind.convention.result.Result;
import org.nageoffer.corpmind.web.Results;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * 认证 REST API（WebFlux 适配：阻塞应用服务运行在 boundedElastic）。
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthApplicationService authApplicationService;

    public AuthController(AuthApplicationService authApplicationService) {
        this.authApplicationService = authApplicationService;
    }

    /**
     * <p><b>方法职责：</b>暴露密码登录接口。</p>
     * <p><b>执行链路：</b>校验 {@link AuthLoginRequest} → {@link AuthApplicationService#login} → {@link Results#success}。</p>
     * <p><b>异常兜底：</b>由全局异常处理器映射 {@link ClientException}。</p>
     * <p><b>返回含义：</b>{@code Result<AuthTokenResult>}。</p>
     */
    @PostMapping("/login")
    public Mono<Result<AuthTokenResult>> login(@Valid @RequestBody AuthLoginRequest request) {
        return Mono.fromCallable(() -> Results.success(authApplicationService.login(
                        new LoginCommand(null, request.getGrantType(), request.getUsername(), request.getPassword()))))
                .subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * <p><b>方法职责：</b>使用 refresh_token 换取新令牌对。</p>
     * <p><b>执行链路：</b>{@link AuthRefreshRequest} → {@link AuthApplicationService#refresh}。</p>
     * <p><b>返回含义：</b>{@code Result<AuthTokenResult>}。</p>
     */
    @PostMapping("/refresh")
    public Mono<Result<AuthTokenResult>> refresh(@Valid @RequestBody AuthRefreshRequest request) {
        return Mono.fromCallable(() -> Results.success(authApplicationService.refresh(
                        new RefreshCommand(null, request.getRefreshToken()))))
                .subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * <p><b>方法职责：</b>登出并黑名单当前 access（可选吊销 refresh）。</p>
     * <p><b>执行链路：</b>解析 Bearer → {@link LogoutCommand} → {@link AuthApplicationService#logout}。</p>
     * <p><b>返回含义：</b>{@code Result<Void>} 成功空数据。</p>
     */
    @PostMapping("/logout")
    public Mono<Result<Void>> logout(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
                                     @RequestBody(required = false) AuthLogoutRequest request) {
        return Mono.fromRunnable(() -> authApplicationService.logout(new LogoutCommand(
                        bearerToken(authorization),
                        request == null ? null : request.getRefreshToken(),
                        request == null || request.getRevokeFamily() == null || request.getRevokeFamily())))
                .thenReturn(Results.success())
                .subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * <p><b>方法职责：</b>返回当前 access 对应用户档案。</p>
     * <p><b>返回含义：</b>{@code Result<UserProfileResult>}。</p>
     */
    @GetMapping("/me")
    public Mono<Result<UserProfileResult>> me(@RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        return Mono.fromCallable(() -> Results.success(authApplicationService.me(bearerToken(authorization))))
                .subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * <p><b>方法职责：</b>从 Authorization 头提取 Bearer token。</p>
     * <p><b>异常兜底：</b>缺失或非 Bearer → {@link AuthErrorCode#ACCESS_TOKEN_INVALID}。</p>
     * <p><b>返回含义：</b>trim 后的 token 字符串。</p>
     */
    private String bearerToken(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new ClientException(AuthErrorCode.ACCESS_TOKEN_INVALID);
        }
        return authorization.substring(7).trim();
    }
}

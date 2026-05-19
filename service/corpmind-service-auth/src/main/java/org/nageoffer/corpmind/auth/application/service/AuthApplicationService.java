package org.nageoffer.corpmind.auth.application.service;

import java.time.Instant;
import java.util.List;
import org.nageoffer.corpmind.auth.application.command.LoginCommand;
import org.nageoffer.corpmind.auth.application.command.LogoutCommand;
import org.nageoffer.corpmind.auth.application.command.RefreshCommand;
import org.nageoffer.corpmind.auth.application.dto.AccessTokenPrincipalResult;
import org.nageoffer.corpmind.auth.application.dto.AuthTokenResult;
import org.nageoffer.corpmind.auth.application.dto.GeneratedRefreshToken;
import org.nageoffer.corpmind.auth.application.dto.IntrospectionResult;
import org.nageoffer.corpmind.auth.application.dto.IssuedAccessToken;
import org.nageoffer.corpmind.auth.application.dto.UserProfileResult;
import org.nageoffer.corpmind.auth.domain.error.AuthErrorCode;
import org.nageoffer.corpmind.auth.domain.model.AccessTokenClaims;
import org.nageoffer.corpmind.auth.domain.model.AuthUser;
import org.nageoffer.corpmind.auth.domain.model.RefreshTokenFamily;
import org.nageoffer.corpmind.auth.domain.model.RefreshTokenSession;
import org.nageoffer.corpmind.auth.domain.repository.RefreshTokenRepository;
import org.nageoffer.corpmind.auth.domain.repository.UserRepository;
import org.nageoffer.corpmind.auth.domain.service.PasswordLoginDomainService;
import org.nageoffer.corpmind.auth.domain.service.RefreshTokenDecision;
import org.nageoffer.corpmind.auth.domain.service.RefreshTokenDomainService;
import org.nageoffer.corpmind.convention.exception.ClientException;
import org.nageoffer.corpmind.user.config.DomainContextInitializer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 认证应用服务：编排登录、刷新、登出、当前用户与令牌内省用例。
 */
@Service
public class AuthApplicationService {

    private final DomainContextInitializer domainContextInitializer;
    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordLoginDomainService passwordLoginDomainService;
    private final RefreshTokenDomainService refreshTokenDomainService;
    private final TokenApplicationService tokenApplicationService;

    public AuthApplicationService(DomainContextInitializer domainContextInitializer,
                                  UserRepository userRepository,
                                  RefreshTokenRepository refreshTokenRepository,
                                  PasswordLoginDomainService passwordLoginDomainService,
                                  RefreshTokenDomainService refreshTokenDomainService,
                                  TokenApplicationService tokenApplicationService) {
        this.domainContextInitializer = domainContextInitializer;
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordLoginDomainService = passwordLoginDomainService;
        this.refreshTokenDomainService = refreshTokenDomainService;
        this.tokenApplicationService = tokenApplicationService;
    }

    /**
     * <p><b>方法职责：</b>密码模式登录，签发 access/refresh 并持久化 refresh 家族与会话。</p>
     * <p><b>执行链路：</b>解析 domain → {@link DomainContextInitializer} → 加载用户 → {@link PasswordLoginDomainService#verify}
     * → 签发 JWT → 新建 family + session → 返回 {@link AuthTokenResult}。</p>
     * <p><b>异常兜底：</b>凭证/用户状态/ grantType 错误抛 {@link ClientException}，事务回滚。</p>
     * <p><b>返回含义：</b>含 Bearer access、refresh 明文（仅本次响应）及用户概要。</p>
     */
    @Transactional
    public AuthTokenResult login(LoginCommand command) {
        Long domainId = command.domainId() == null ? tokenApplicationService.defaultDomainId() : command.domainId();
        validateGrantType(command.grantType());
        domainContextInitializer.applyDomain(String.valueOf(domainId));
        AuthUser authUser = loadUserByUsername(domainId, command.username());
        passwordLoginDomainService.verify(authUser, command.password());
        IssuedAccessToken issuedAccessToken = tokenApplicationService.issueAccessToken(authUser);
        GeneratedRefreshToken generatedRefreshToken = tokenApplicationService.generateRefreshToken();
        Instant now = tokenApplicationService.now();
        String familyId = generatedRefreshToken.tokenId();
        refreshTokenRepository.saveFamily(RefreshTokenFamily.builder()
                .domainId(domainId)
                .familyId(familyId)
                .userId(authUser.getId())
                .clientId(tokenApplicationService.defaultClientId())
                .deviceHash(tokenApplicationService.defaultDeviceHash())
                .status("ACTIVE")
                .expiresAt(generatedRefreshToken.expiresAt())
                .lastRotatedAt(now)
                .build());
        refreshTokenRepository.saveToken(buildSession(authUser, issuedAccessToken, generatedRefreshToken, familyId, null));
        return buildTokenResult(authUser, issuedAccessToken, generatedRefreshToken.rawToken());
    }

    /**
     * <p><b>方法职责：</b>使用 refresh 令牌轮换 access/refresh，检测重放并吊销家族。</p>
     * <p><b>执行链路：</b>domain 上下文 → hash refresh → 查 session → {@link RefreshTokenDomainService#evaluate}
     * → 标记已用/旋转 family → 签发新令牌对 → 保存子 session（parent 指向旧 tokenId）。</p>
     * <p><b>异常兜底：</b>REJECT → {@link AuthErrorCode#REFRESH_TOKEN_INVALID}；REVOKE_FAMILY → 吊销并 {@link AuthErrorCode#REFRESH_TOKEN_REPLAYED}。</p>
     * <p><b>返回含义：</b>新的 {@link AuthTokenResult}，旧 refresh 不可再次使用。</p>
     */
    @Transactional
    public AuthTokenResult refresh(RefreshCommand command) {
        Long domainId = command.domainId() == null ? tokenApplicationService.defaultDomainId() : command.domainId();
        domainContextInitializer.applyDomain(String.valueOf(domainId));
        String refreshTokenHash = tokenApplicationService.hashRefreshToken(command.refreshToken());
        RefreshTokenSession tokenSession = refreshTokenRepository.findTokenByHash(domainId, refreshTokenHash)
                .orElseThrow(() -> new ClientException(AuthErrorCode.REFRESH_TOKEN_INVALID));
        Instant now = tokenApplicationService.now();
        RefreshTokenDecision decision = refreshTokenDomainService.evaluate(tokenSession, now);
        if (decision.action() == RefreshTokenDecision.Action.REJECT) {
            throw new ClientException(AuthErrorCode.REFRESH_TOKEN_INVALID);
        }
        if (decision.action() == RefreshTokenDecision.Action.REVOKE_FAMILY) {
            refreshTokenRepository.revokeFamily(domainId, tokenSession.getFamilyId(), decision.revokeReason(), now);
            throw new ClientException(AuthErrorCode.REFRESH_TOKEN_REPLAYED);
        }
        refreshTokenRepository.markUsed(domainId, tokenSession.getTokenId(), now);
        refreshTokenRepository.touchFamilyRotation(domainId, tokenSession.getFamilyId(), now);
        AuthUser authUser = loadUserById(domainId, tokenSession.getUserId());
        IssuedAccessToken issuedAccessToken = tokenApplicationService.issueAccessToken(authUser);
        GeneratedRefreshToken generatedRefreshToken = tokenApplicationService.generateRefreshToken();
        refreshTokenRepository.saveToken(buildSession(
                authUser,
                issuedAccessToken,
                generatedRefreshToken,
                tokenSession.getFamilyId(),
                tokenSession.getTokenId()));
        return buildTokenResult(authUser, issuedAccessToken, generatedRefreshToken.rawToken());
    }

    /**
     * <p><b>方法职责：</b>登出：可选吊销 refresh 家族/单 token，并将当前 access jti 加入黑名单。</p>
     * <p><b>执行链路：</b>校验 access → domain 上下文 → 可选 refresh hash 查库吊销 → {@link TokenApplicationService#blacklistAccessToken}。</p>
     * <p><b>异常兜底：</b>access 无效抛 {@link ClientException}；refresh 不存在则仅黑名单 access。</p>
     * <p><b>返回含义：</b>void。</p>
     */
    @Transactional
    public void logout(LogoutCommand command) {
        AccessTokenClaims claims = tokenApplicationService.verifyAccessToken(command.accessToken());
        domainContextInitializer.applyDomain(String.valueOf(claims.getDomainId()));
        if (StringUtils.hasText(command.refreshToken())) {
            String refreshTokenHash = tokenApplicationService.hashRefreshToken(command.refreshToken());
            refreshTokenRepository.findTokenByHash(claims.getDomainId(), refreshTokenHash).ifPresent(tokenSession -> {
                if (command.revokeFamily()) {
                    refreshTokenRepository.revokeFamily(claims.getDomainId(), tokenSession.getFamilyId(), "USER_LOGOUT", tokenApplicationService.now());
                } else {
                    refreshTokenRepository.revokeToken(claims.getDomainId(), tokenSession.getTokenId(), tokenApplicationService.now());
                }
            });
        }
        tokenApplicationService.blacklistAccessToken(claims);
    }

    /**
     * <p><b>方法职责：</b>根据 access 令牌返回当前用户档案（从 JWT claims 映射）。</p>
     * <p><b>执行链路：</b>{@link TokenApplicationService#verifyAccessToken} → {@link #toUserProfile}。</p>
     * <p><b>异常兜底：</b>校验失败抛 {@link ClientException}。</p>
     * <p><b>返回含义：</b>{@link UserProfileResult}。</p>
     */
    public UserProfileResult me(String accessToken) {
        return toUserProfile(tokenApplicationService.verifyAccessToken(accessToken));
    }

    /**
     * <p><b>方法职责：</b>供网关 gRPC 调用的令牌内省，不抛错而返回 active/error 结构。</p>
     * <p><b>执行链路：</b>尝试 {@link TokenApplicationService#verifyAccessToken} → 成功则组装 principal；失败捕获 {@link ClientException} 填错误码。</p>
     * <p><b>异常兜底：</b>仅捕获 {@link ClientException}，其它异常仍向上冒泡。</p>
     * <p><b>返回含义：</b>{@link IntrospectionResult#isActive()} 为 false 时网关应拒绝；true 时携带 {@link AccessTokenPrincipalResult}。</p>
     */
    public IntrospectionResult introspect(String accessToken) {
        try {
            AccessTokenClaims claims = tokenApplicationService.verifyAccessToken(accessToken);
            return IntrospectionResult.builder()
                    .active(true)
                    .principal(AccessTokenPrincipalResult.builder()
                            .userId(String.valueOf(claims.getUserId()))
                            .username(claims.getUsername())
                            .displayName(claims.getDisplayName())
                            .domainId(String.valueOf(claims.getDomainId()))
                            .deptId(claims.getDeptId())
                            .roleCodes(List.copyOf(claims.getRoleCodes()))
                            .tokenVersion(claims.getTokenVersion())
                            .jti(claims.getJti())
                            .build())
                    .build();
        } catch (ClientException exception) {
            return IntrospectionResult.builder()
                    .active(false)
                    .errorCode(exception.getErrorCode())
                    .errorMessage(exception.getErrorMessage())
                    .build();
        }
    }

    private void validateGrantType(String grantType) {
        if (StringUtils.hasText(grantType) && !"password".equalsIgnoreCase(grantType)) {
            throw new ClientException(AuthErrorCode.UNSUPPORTED_GRANT_TYPE);
        }
    }

    private AuthUser loadUserByUsername(Long domainId, String username) {
        AuthUser authUser = userRepository.findByDomainAndUsername(domainId, username)
                .orElseThrow(() -> new ClientException(AuthErrorCode.INVALID_CREDENTIALS));
        return authUser.withRoleCodes(userRepository.findRoleCodes(domainId, authUser.getId()));
    }

    private AuthUser loadUserById(Long domainId, Long userId) {
        AuthUser authUser = userRepository.findById(domainId, userId)
                .orElseThrow(() -> new ClientException(AuthErrorCode.ACCESS_TOKEN_INVALID));
        return authUser.withRoleCodes(userRepository.findRoleCodes(domainId, authUser.getId()));
    }

    private RefreshTokenSession buildSession(AuthUser authUser,
                                             IssuedAccessToken issuedAccessToken,
                                             GeneratedRefreshToken generatedRefreshToken,
                                             String familyId,
                                             String parentTokenId) {
        return RefreshTokenSession.builder()
                .domainId(authUser.getDomainId())
                .tokenId(generatedRefreshToken.tokenId())
                .familyId(familyId)
                .userId(authUser.getId())
                .tokenHash(generatedRefreshToken.tokenHash())
                .parentTokenId(parentTokenId)
                .accessJti(issuedAccessToken.claims().getJti())
                .tokenVersion(authUser.effectiveTokenVersion())
                .status("ACTIVE")
                .accessExpiresAt(issuedAccessToken.claims().getExpiresAt())
                .expiresAt(generatedRefreshToken.expiresAt())
                .familyStatus("ACTIVE")
                .familyExpiresAt(generatedRefreshToken.expiresAt())
                .clientId(tokenApplicationService.defaultClientId())
                .deviceHash(tokenApplicationService.defaultDeviceHash())
                .lastRotatedAt(tokenApplicationService.now())
                .build();
    }

    private AuthTokenResult buildTokenResult(AuthUser authUser,
                                             IssuedAccessToken issuedAccessToken,
                                             String rawRefreshToken) {
        return AuthTokenResult.builder()
                .accessToken(issuedAccessToken.token())
                .refreshToken(rawRefreshToken)
                .tokenType("Bearer")
                .expiresIn(tokenApplicationService.accessTokenExpiresInSeconds())
                .user(UserProfileResult.builder()
                        .id(authUser.getId())
                        .username(authUser.getUsername())
                        .displayName(authUser.getDisplayName())
                        .email(authUser.getEmail())
                        .avatarUrl(authUser.getAvatarUrl())
                        .domainId(authUser.getDomainId())
                        .roles(List.copyOf(authUser.getRoleCodes()))
                        .createdAt(authUser.getCreatedAt())
                        .build())
                .build();
    }

    private UserProfileResult toUserProfile(AccessTokenClaims claims) {
        return UserProfileResult.builder()
                .id(claims.getUserId())
                .username(claims.getUsername())
                .displayName(claims.getDisplayName())
                .email(claims.getEmail())
                .avatarUrl(claims.getAvatarUrl())
                .domainId(claims.getDomainId())
                .roles(List.copyOf(claims.getRoleCodes()))
                .createdAt(claims.getCreatedAt())
                .build();
    }
}

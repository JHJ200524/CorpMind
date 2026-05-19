package org.nageoffer.corpmind.auth.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.nageoffer.corpmind.auth.application.command.LoginCommand;
import org.nageoffer.corpmind.auth.application.dto.AuthTokenResult;
import org.nageoffer.corpmind.auth.application.dto.GeneratedRefreshToken;
import org.nageoffer.corpmind.auth.application.dto.IssuedAccessToken;
import org.nageoffer.corpmind.auth.domain.model.AccessTokenClaims;
import org.nageoffer.corpmind.auth.domain.model.AuthUser;
import org.nageoffer.corpmind.auth.domain.repository.RefreshTokenRepository;
import org.nageoffer.corpmind.auth.domain.repository.UserRepository;
import org.nageoffer.corpmind.auth.domain.service.PasswordLoginDomainService;
import org.nageoffer.corpmind.auth.domain.service.RefreshTokenDomainService;
import org.nageoffer.corpmind.user.config.DomainContextInitializer;

class AuthApplicationServiceTest {

    @Test
    void shouldPersistLoginSessionAndReturnTokens() {
        DomainContextInitializer domainContextInitializer = mock(DomainContextInitializer.class);
        UserRepository userRepository = mock(UserRepository.class);
        RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
        PasswordLoginDomainService passwordLoginDomainService = mock(PasswordLoginDomainService.class);
        RefreshTokenDomainService refreshTokenDomainService = mock(RefreshTokenDomainService.class);
        TokenApplicationService tokenApplicationService = mock(TokenApplicationService.class);
        AuthApplicationService applicationService = new AuthApplicationService(
                domainContextInitializer,
                userRepository,
                refreshTokenRepository,
                passwordLoginDomainService,
                refreshTokenDomainService,
                tokenApplicationService);

        AuthUser authUser = AuthUser.builder()
                .id(1001L)
                .domainId(1L)
                .username("admin")
                .displayName("CorpMind Admin")
                .email("admin@corpmind.local")
                .createdAt(Instant.parse("2026-05-01T00:00:00Z"))
                .roleCodes(List.of("SYSTEM_ADMIN"))
                .tokenVersion(1L)
                .build();
        AccessTokenClaims claims = AccessTokenClaims.builder()
                .userId(1001L)
                .username("admin")
                .displayName("CorpMind Admin")
                .domainId(1L)
                .roleCodes(List.of("SYSTEM_ADMIN"))
                .tokenVersion(1L)
                .jti("jti-1")
                .issuedAt(Instant.parse("2026-05-18T04:00:00Z"))
                .expiresAt(Instant.parse("2026-05-18T06:00:00Z"))
                .build();

        when(tokenApplicationService.defaultDomainId()).thenReturn(1L);
        when(userRepository.findByDomainAndUsername(1L, "admin")).thenReturn(Optional.of(authUser));
        when(userRepository.findRoleCodes(1L, 1001L)).thenReturn(List.of("SYSTEM_ADMIN"));
        doNothing().when(passwordLoginDomainService).verify(any(AuthUser.class), eq("secret"));
        when(tokenApplicationService.issueAccessToken(any(AuthUser.class)))
                .thenReturn(new IssuedAccessToken("access-token", claims));
        when(tokenApplicationService.generateRefreshToken())
                .thenReturn(new GeneratedRefreshToken(
                        "family-1",
                        "refresh-token",
                        "refresh-hash",
                        Instant.parse("2026-06-18T04:00:00Z")));
        when(tokenApplicationService.now()).thenReturn(Instant.parse("2026-05-18T04:00:00Z"));
        when(tokenApplicationService.defaultClientId()).thenReturn("corpmind-web");
        when(tokenApplicationService.defaultDeviceHash()).thenReturn("device-hash");
        when(tokenApplicationService.accessTokenExpiresInSeconds()).thenReturn(7200L);

        AuthTokenResult result = applicationService.login(new LoginCommand(1L, "password", "admin", "secret"));

        assertEquals("access-token", result.getAccessToken());
        assertEquals("refresh-token", result.getRefreshToken());
        verify(domainContextInitializer).applyDomain("1");
        verify(refreshTokenRepository).saveFamily(any());
        verify(refreshTokenRepository).saveToken(any());
    }
}

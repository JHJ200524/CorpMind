package org.nageoffer.corpmind.auth.domain.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.nageoffer.corpmind.auth.domain.model.AuthUser;
import org.nageoffer.corpmind.auth.domain.port.PasswordHasher;
import org.nageoffer.corpmind.convention.exception.ClientException;

class PasswordLoginDomainServiceTest {

    @Test
    void shouldAuthenticateActiveUserWithMatchingPassword() {
        PasswordHasher passwordHasher = Mockito.mock(PasswordHasher.class);
        when(passwordHasher.matches("secret", "{bcrypt}hash")).thenReturn(true);
        PasswordLoginDomainService domainService = new PasswordLoginDomainService(passwordHasher);

        assertDoesNotThrow(() -> domainService.verify(activeUser(), "secret"));
    }

    @Test
    void shouldRejectInvalidPassword() {
        PasswordHasher passwordHasher = Mockito.mock(PasswordHasher.class);
        when(passwordHasher.matches("wrong", "{bcrypt}hash")).thenReturn(false);
        PasswordLoginDomainService domainService = new PasswordLoginDomainService(passwordHasher);

        assertThrows(ClientException.class, () -> domainService.verify(activeUser(), "wrong"));
    }

    @Test
    void shouldRejectDisabledUser() {
        PasswordHasher passwordHasher = Mockito.mock(PasswordHasher.class);
        PasswordLoginDomainService domainService = new PasswordLoginDomainService(passwordHasher);
        AuthUser disabled = activeUser();
        disabled.setUserStatus("DISABLED");

        assertThrows(ClientException.class, () -> domainService.verify(disabled, "secret"));
    }

    private AuthUser activeUser() {
        return AuthUser.builder()
                .id(1001L)
                .domainId(1L)
                .username("admin")
                .displayName("CorpMind Admin")
                .passwordHash("{bcrypt}hash")
                .userStatus("ACTIVE")
                .passwordCredentialStatus("ACTIVE")
                .tokenVersion(1L)
                .roleCodes(List.of("SYSTEM_ADMIN"))
                .build();
    }
}

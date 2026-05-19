package org.nageoffer.corpmind.auth.infrastructure.security;

import org.nageoffer.corpmind.auth.domain.port.PasswordHasher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DelegatingPasswordHasher implements PasswordHasher {

    private final PasswordEncoder passwordEncoder;

    public DelegatingPasswordHasher(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public boolean matches(String rawPassword, String encodedPassword) {
        return passwordEncoder.matches(rawPassword, encodedPassword);
    }
}

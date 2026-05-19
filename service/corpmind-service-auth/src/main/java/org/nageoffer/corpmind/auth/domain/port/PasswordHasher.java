package org.nageoffer.corpmind.auth.domain.port;

public interface PasswordHasher {

    boolean matches(String rawPassword, String encodedPassword);
}

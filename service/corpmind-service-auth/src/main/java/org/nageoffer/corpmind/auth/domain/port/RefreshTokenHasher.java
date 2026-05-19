package org.nageoffer.corpmind.auth.domain.port;

public interface RefreshTokenHasher {

    String hash(String rawToken);
}

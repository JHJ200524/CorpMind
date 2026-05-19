package org.nageoffer.corpmind.auth.application.dto;

import java.time.Instant;

public record GeneratedRefreshToken(String tokenId, String rawToken, String tokenHash, Instant expiresAt) {
}

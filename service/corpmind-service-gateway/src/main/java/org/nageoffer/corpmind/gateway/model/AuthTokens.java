package org.nageoffer.corpmind.gateway.model;

import lombok.Builder;

@Builder
public record AuthTokens(
        String accessToken,
        String refreshToken,
        long expiresInSeconds,
        GatewayUserPrincipal user
) {
}

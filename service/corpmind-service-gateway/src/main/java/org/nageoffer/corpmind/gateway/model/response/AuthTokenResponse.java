package org.nageoffer.corpmind.gateway.model.response;

import java.util.List;
import lombok.Builder;

@Builder
public record AuthTokenResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn,
        UserProfileResponse user
) {
}

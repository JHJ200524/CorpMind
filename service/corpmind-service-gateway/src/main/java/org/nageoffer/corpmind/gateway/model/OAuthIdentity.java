package org.nageoffer.corpmind.gateway.model;

import lombok.Builder;

@Builder
public record OAuthIdentity(
        String provider,
        String openid,
        String unionid,
        String nickname
) {
}

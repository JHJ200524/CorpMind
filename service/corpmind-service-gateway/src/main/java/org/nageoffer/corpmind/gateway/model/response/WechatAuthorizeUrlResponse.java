package org.nageoffer.corpmind.gateway.model.response;

import lombok.Builder;

@Builder
public record WechatAuthorizeUrlResponse(
        String authorizeUrl,
        String state,
        long expiresIn
) {
}

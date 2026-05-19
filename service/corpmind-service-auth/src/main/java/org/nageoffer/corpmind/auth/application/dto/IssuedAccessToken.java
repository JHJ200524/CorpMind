package org.nageoffer.corpmind.auth.application.dto;

import org.nageoffer.corpmind.auth.domain.model.AccessTokenClaims;

public record IssuedAccessToken(String token, AccessTokenClaims claims) {
}

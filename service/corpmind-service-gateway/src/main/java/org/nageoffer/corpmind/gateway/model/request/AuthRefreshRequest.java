package org.nageoffer.corpmind.gateway.model.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class AuthRefreshRequest {

    @NotBlank
    private String refreshToken;

    @NotBlank
    private String clientId;

    @NotBlank
    private String deviceHash;
}

package org.nageoffer.corpmind.auth.interfaces.rest.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * POST {@code /api/v1/auth/login} 请求体。
 */
@Data
public class AuthLoginRequest {

    /** OAuth2 风格，当前仅支持 {@code password}。 */
    @JsonProperty("grant_type")
    private String grantType;

    @NotBlank(message = "username must not be blank")
    private String username;

    @NotBlank(message = "password must not be blank")
    private String password;
}

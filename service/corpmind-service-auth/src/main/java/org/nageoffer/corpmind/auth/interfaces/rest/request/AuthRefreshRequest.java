package org.nageoffer.corpmind.auth.interfaces.rest.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class AuthRefreshRequest {

    @NotBlank(message = "refresh_token must not be blank")
    @JsonProperty("refresh_token")
    private String refreshToken;
}

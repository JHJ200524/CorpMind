package org.nageoffer.corpmind.auth.interfaces.rest.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class AuthLogoutRequest {

    @JsonProperty("refresh_token")
    private String refreshToken;

    @JsonProperty("revoke_family")
    private Boolean revokeFamily = Boolean.TRUE;
}

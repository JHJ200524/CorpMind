package org.nageoffer.corpmind.gateway.model.request;

import lombok.Data;

@Data
public class AuthLogoutRequest {

    private String refreshToken;
}

package org.nageoffer.corpmind.auth.domain.error;

import org.nageoffer.corpmind.convention.errorcode.IErrorCode;

/**
 * Auth 领域业务错误码（对接统一 {@link IErrorCode}）。
 */
public enum AuthErrorCode implements IErrorCode {

    UNSUPPORTED_GRANT_TYPE("AUTH-001", "unsupported grant type", 400),
    INVALID_CREDENTIALS("AUTH-002", "invalid username or password", 401),
    USER_DISABLED("AUTH-003", "user is disabled", 403),
    ACCESS_TOKEN_INVALID("AUTH-004", "access token is invalid", 401),
    ACCESS_TOKEN_EXPIRED("AUTH-005", "access token is expired", 401),
    REFRESH_TOKEN_INVALID("AUTH-006", "refresh token is invalid", 401),
    REFRESH_TOKEN_REPLAYED("AUTH-007", "refresh token replay detected", 401),
    OAUTH_NOT_ENABLED("AUTH-008", "oauth login is not enabled", 400);

    private final String code;

    private final String message;

    private final int httpStatus;

    AuthErrorCode(String code, String message, int httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }

    @Override
    public String code() {
        return code;
    }

    @Override
    public String message() {
        return message;
    }

    @Override
    public int httpStatus() {
        return httpStatus;
    }
}

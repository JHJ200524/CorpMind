package org.nageoffer.corpmind.auth.application.command;

public record LogoutCommand(String accessToken, String refreshToken, boolean revokeFamily) {
}

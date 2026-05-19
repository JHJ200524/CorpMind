package org.nageoffer.corpmind.auth.application.command;

public record RefreshCommand(Long domainId, String refreshToken) {
}

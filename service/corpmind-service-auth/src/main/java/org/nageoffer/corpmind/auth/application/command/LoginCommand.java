package org.nageoffer.corpmind.auth.application.command;

public record LoginCommand(Long domainId, String grantType, String username, String password) {
}

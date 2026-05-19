package org.nageoffer.corpmind.auth.infrastructure.persistence.model;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class UserAuthRow {

    private Long id;

    private Long domainId;

    private String username;

    private String displayName;

    private String email;

    private String avatarUrl;

    private String deptId;

    private String userStatus;

    private String passwordCredentialStatus;

    private String passwordHash;

    private Long tokenVersion;

    private LocalDateTime createdAt;
}

package org.nageoffer.corpmind.auth.application.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccessTokenPrincipalResult {

    String userId;

    String username;

    String displayName;

    String domainId;

    String deptId;

    List<String> roleCodes;

    Long tokenVersion;

    String jti;
}

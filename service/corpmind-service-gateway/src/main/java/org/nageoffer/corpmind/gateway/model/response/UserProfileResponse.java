package org.nageoffer.corpmind.gateway.model.response;

import java.util.List;
import lombok.Builder;

@Builder
public record UserProfileResponse(
        String id,
        String username,
        String displayName,
        String domainId,
        String deptId,
        List<String> roleCodes,
        long tokenVersion
) {
}

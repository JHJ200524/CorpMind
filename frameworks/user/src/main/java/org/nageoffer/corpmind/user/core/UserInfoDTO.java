package org.nageoffer.corpmind.user.core;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserInfoDTO {

    private String userId;

    private String departmentId;

    private String role;

    private String domainId;

    private String requestId;
}

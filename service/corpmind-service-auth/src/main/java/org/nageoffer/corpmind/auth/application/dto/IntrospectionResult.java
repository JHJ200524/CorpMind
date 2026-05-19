package org.nageoffer.corpmind.auth.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 令牌内省结果（HTTP/gRPC 共用）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class IntrospectionResult {

    /** 令牌是否有效且未登出黑名单。 */
    boolean active;

    /** 无效时的业务错误码。 */
    String errorCode;

    /** 无效时的说明。 */
    String errorMessage;

    /** 有效时的用户主体快照。 */
    AccessTokenPrincipalResult principal;
}

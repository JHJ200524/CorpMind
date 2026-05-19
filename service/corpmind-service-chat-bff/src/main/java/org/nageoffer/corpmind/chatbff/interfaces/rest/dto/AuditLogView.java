package org.nageoffer.corpmind.chatbff.interfaces.rest.dto;

import java.time.LocalDateTime;
import lombok.Builder;
import lombok.Data;

/** 审计日志列表项视图。 */
@Data
@Builder
public class AuditLogView {
    private Long auditLogId;
    private Long userId;
    private String action;
    private String resourceType;
    private String resourceId;
    private String result;
    private String traceId;
    private LocalDateTime createdAt;
}

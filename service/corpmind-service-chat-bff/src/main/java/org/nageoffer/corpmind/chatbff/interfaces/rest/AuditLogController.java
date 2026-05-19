package org.nageoffer.corpmind.chatbff.interfaces.rest;

import org.nageoffer.corpmind.chatbff.application.service.AuditLogApplicationService;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.AuditLogView;
import org.nageoffer.corpmind.convention.page.PageResponse;
import org.nageoffer.corpmind.convention.result.Result;
import org.nageoffer.corpmind.web.Results;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 审计日志查询 API（管理员）。 */
@RestController
@RequestMapping("/api/v1/audit-logs")
public class AuditLogController {

    private final AuditLogApplicationService auditLogApplicationService;

    public AuditLogController(AuditLogApplicationService auditLogApplicationService) {
        this.auditLogApplicationService = auditLogApplicationService;
    }

    @GetMapping
    public Result<PageResponse<AuditLogView>> list(@RequestParam(defaultValue = "1") long page,
                                                   @RequestParam(name = "page_size", defaultValue = "20") long pageSize,
                                                   @RequestParam(name = "operator_user_id", required = false) Long operatorUserId,
                                                   @RequestParam(name = "resource_type", required = false) String resourceType,
                                                   @RequestParam(name = "resource_id", required = false) String resourceId,
                                                   @RequestParam(required = false) String action) {
        return Results.success(auditLogApplicationService.list(page, pageSize, operatorUserId, resourceType, resourceId, action));
    }
}

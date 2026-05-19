package org.nageoffer.corpmind.chatbff.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.nageoffer.corpmind.chatbff.application.support.CurrentUser;
import org.nageoffer.corpmind.chatbff.application.support.PageSupport;
import org.nageoffer.corpmind.chatbff.infrastructure.persistence.entity.AuditLogEntity;
import org.nageoffer.corpmind.chatbff.infrastructure.persistence.mapper.AuditLogMapper;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.AuditLogView;
import org.nageoffer.corpmind.convention.exception.ClientException;
import org.nageoffer.corpmind.convention.page.PageResponse;
import org.nageoffer.corpmind.user.config.DomainContextInitializer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** 审计日志只读查询（仅 SYSTEM_ADMIN）。 */
@Service
public class AuditLogApplicationService {

    private final AuditLogMapper auditLogMapper;
    private final CurrentUser currentUser;
    private final DomainContextInitializer domainContextInitializer;

    public AuditLogApplicationService(AuditLogMapper auditLogMapper,
                                      CurrentUser currentUser,
                                      DomainContextInitializer domainContextInitializer) {
        this.auditLogMapper = auditLogMapper;
        this.currentUser = currentUser;
        this.domainContextInitializer = domainContextInitializer;
    }

    /**
     * <p><b>方法职责：</b>分页查询本域审计日志。</p>
     * <p><b>执行链路：</b>校验 admin → 条件分页查询 → 转 {@link AuditLogView}。</p>
     * <p><b>异常兜底：</b>非管理员 {@link ClientException}。</p>
     * <p><b>返回含义：</b>{@link PageResponse} 列表。</p>
     */
    @Transactional(readOnly = true)
    public PageResponse<AuditLogView> list(long page, long pageSize, Long operatorUserId,
                                           String resourceType, String resourceId, String action) {
        if (!currentUser.isAdmin()) {
            throw new ClientException("Only SYSTEM_ADMIN can query audit logs");
        }
        domainContextInitializer.applyCurrentDomain();
        Page<AuditLogEntity> result = auditLogMapper.selectPage(PageSupport.page(page, pageSize),
                new LambdaQueryWrapper<AuditLogEntity>()
                        .eq(AuditLogEntity::getDomainId, currentUser.domainId())
                        .eq(operatorUserId != null, AuditLogEntity::getUserId, operatorUserId)
                        .eq(StringUtils.hasText(resourceType), AuditLogEntity::getResourceType, resourceType)
                        .eq(StringUtils.hasText(resourceId), AuditLogEntity::getResourceId, resourceId)
                        .eq(StringUtils.hasText(action), AuditLogEntity::getAction, action)
                        .orderByDesc(AuditLogEntity::getCreatedAt));
        Page<AuditLogView> converted = (Page<AuditLogView>) result.convert(this::toView);
        return PageSupport.response(converted);
    }

    private AuditLogView toView(AuditLogEntity entity) {
        return AuditLogView.builder()
                .auditLogId(entity.getId())
                .userId(entity.getUserId())
                .action(entity.getAction())
                .resourceType(entity.getResourceType())
                .resourceId(entity.getResourceId())
                .result(entity.getResult())
                .traceId(entity.getTraceId())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

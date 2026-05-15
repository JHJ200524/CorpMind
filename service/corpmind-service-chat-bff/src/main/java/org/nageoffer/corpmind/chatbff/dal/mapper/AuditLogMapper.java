package org.nageoffer.corpmind.chatbff.dal.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.nageoffer.corpmind.chatbff.dal.entity.AuditLogEntity;

/**
 * {@link AuditLogEntity} 的 MyBatis-Plus Mapper。
 * <p>表名 {@code audit_logs}；敏感操作审计写入与合规追溯。
 * </p>
 */
public interface AuditLogMapper extends BaseMapper<AuditLogEntity> {
}

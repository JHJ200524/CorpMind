package org.nageoffer.corpmind.data.config;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import java.time.LocalDateTime;
import org.apache.ibatis.reflection.MetaObject;
import org.nageoffer.corpmind.data.support.DomainSupport;

/**
 * MyBatis-Plus 插入/更新时自动填充 {@link org.nageoffer.corpmind.data.entity.BaseEntity} 公共列。
 */
public class DomainAuditMetaObjectHandler implements MetaObjectHandler {

    /** {@inheritDoc} */
    @Override
    public void insertFill(MetaObject metaObject) {
        Long domainId = DomainSupport.currentDomainIdOrNull();
        if (domainId != null && getFieldValByName("domainId", metaObject) == null) {
            setFieldValByName("domainId", domainId, metaObject);
        }
        LocalDateTime now = LocalDateTime.now();
        if (getFieldValByName("createdAt", metaObject) == null) {
            setFieldValByName("createdAt", now, metaObject);
        }
        if (getFieldValByName("updatedAt", metaObject) == null) {
            setFieldValByName("updatedAt", now, metaObject);
        }
    }

    /** {@inheritDoc} */
    @Override
    public void updateFill(MetaObject metaObject) {
        setFieldValByName("updatedAt", LocalDateTime.now(), metaObject);
    }
}

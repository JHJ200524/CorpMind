package org.nageoffer.corpmind.chatbff.dal.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.nageoffer.corpmind.chatbff.dal.entity.KnowledgeBaseEntity;

/**
 * {@link KnowledgeBaseEntity} 的 MyBatis-Plus Mapper。
 * <p>表名 {@code knowledge_bases}；KB 创建 API 持久化后替代内存 ID 序列。
 * </p>
 */
public interface KnowledgeBaseMapper extends BaseMapper<KnowledgeBaseEntity> {
}

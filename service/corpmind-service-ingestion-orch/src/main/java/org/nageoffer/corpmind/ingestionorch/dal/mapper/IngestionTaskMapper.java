package org.nageoffer.corpmind.ingestionorch.dal.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.nageoffer.corpmind.ingestionorch.dal.entity.IngestionTaskEntity;

/**
 * {@link IngestionTaskEntity} 的 MyBatis-Plus Mapper。
 * <p>
 * 继承 {@link BaseMapper} 后具备标准 CRUD；复杂查询可在 XML 或 {@code @Select} 中扩展。
 * </p>
 */
public interface IngestionTaskMapper extends BaseMapper<IngestionTaskEntity> {
}

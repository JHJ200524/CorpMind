package org.nageoffer.corpmind.chatbff.dal.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.nageoffer.corpmind.chatbff.dal.entity.SessionEntity;

/**
 * {@link SessionEntity} 的 MyBatis-Plus Mapper。
 * <p>表名 {@code sessions}；{@link org.nageoffer.corpmind.chatbff.service.impl.SessionServiceImpl} 接入后用于 list/create。
 * </p>
 */
public interface SessionMapper extends BaseMapper<SessionEntity> {
}

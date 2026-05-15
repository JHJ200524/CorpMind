package org.nageoffer.corpmind.chatbff.dal.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.nageoffer.corpmind.chatbff.dal.entity.ConversationEntity;

/**
 * {@link ConversationEntity} 的 MyBatis-Plus Mapper。
 * <p>表名 {@code conversations}；流式对话结束后按 sessionId + turnNo 写入问答与引用 JSON。
 * </p>
 */
public interface ConversationMapper extends BaseMapper<ConversationEntity> {
}

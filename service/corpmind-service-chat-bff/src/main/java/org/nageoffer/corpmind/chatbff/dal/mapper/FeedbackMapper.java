package org.nageoffer.corpmind.chatbff.dal.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.nageoffer.corpmind.chatbff.dal.entity.FeedbackEntity;

/**
 * {@link FeedbackEntity} 的 MyBatis-Plus Mapper。
 * <p>表名 {@code feedback}；用户点赞/点踩与纠错建议落库。
 * </p>
 */
public interface FeedbackMapper extends BaseMapper<FeedbackEntity> {
}

package org.nageoffer.corpmind.chatbff.service;

import org.nageoffer.corpmind.chatbff.model.request.FeedbackCreateRequest;
import org.nageoffer.corpmind.chatbff.model.response.FeedbackResponse;

/**
 * 用户反馈领域服务。
 * <p>当前默认实现为内存桩 {@link org.nageoffer.corpmind.chatbff.service.impl.FeedbackServiceImpl}。
 * </p>
 */
public interface FeedbackService {

    /**
     * @param request 反馈内容（conversationId、评分等）
     * @return 持久化或记录后的反馈视图
     */
    FeedbackResponse create(FeedbackCreateRequest request);
}

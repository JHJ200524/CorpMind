package org.nageoffer.corpmind.chatbff.service.impl;

import java.util.concurrent.atomic.AtomicLong;
import org.nageoffer.corpmind.chatbff.model.request.FeedbackCreateRequest;
import org.nageoffer.corpmind.chatbff.model.response.FeedbackResponse;
import org.nageoffer.corpmind.chatbff.service.FeedbackService;
import org.nageoffer.corpmind.user.config.DomainContextInitializer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@link FeedbackService} 内存桩实现：记录评分与关联会话 id。
 */
@Service
public class FeedbackServiceImpl implements FeedbackService {

    /** 桩阶段反馈主键序列。 */
    private static final AtomicLong ID_SEQUENCE = new AtomicLong(1L);

    /** 多租户域上下文。 */
    private final DomainContextInitializer domainContextInitializer;

    /**
     * @param domainContextInitializer 多租户域上下文
     */
    public FeedbackServiceImpl(DomainContextInitializer domainContextInitializer) {
        // 保存域初始化器
        this.domainContextInitializer = domainContextInitializer;
    }

    /** {@inheritDoc} */
    @Override
    @Transactional
    public FeedbackResponse create(FeedbackCreateRequest request) {
        // 写入 tenant 等，供后续 FeedbackMapper 使用
        domainContextInitializer.applyCurrentDomain();
        // rating 已在 Controller 层约束 [-1,1]；correctionSuggestion 桩阶段未持久化
        long feedbackId = ID_SEQUENCE.getAndIncrement();
        // 构建响应（未写 feedback 表）
        return FeedbackResponse.builder()
                .id(feedbackId)
                .conversationId(request.getConversationId())
                .rating(request.getRating())
                .status("RECORDED")
                .build();
    }
}

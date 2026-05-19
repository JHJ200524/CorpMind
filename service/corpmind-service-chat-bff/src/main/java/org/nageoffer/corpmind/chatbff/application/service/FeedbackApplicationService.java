package org.nageoffer.corpmind.chatbff.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.nageoffer.corpmind.chatbff.application.support.CurrentUser;
import org.nageoffer.corpmind.chatbff.infrastructure.persistence.entity.ConversationEntity;
import org.nageoffer.corpmind.chatbff.infrastructure.persistence.entity.FeedbackEntity;
import org.nageoffer.corpmind.chatbff.infrastructure.persistence.mapper.ConversationMapper;
import org.nageoffer.corpmind.chatbff.infrastructure.persistence.mapper.FeedbackMapper;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.FeedbackSubmitRequest;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.FeedbackView;
import org.nageoffer.corpmind.convention.exception.ClientException;
import org.nageoffer.corpmind.user.config.DomainContextInitializer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 对话轮次反馈提交与 upsert。 */
@Service
public class FeedbackApplicationService {

    private final FeedbackMapper feedbackMapper;
    private final ConversationMapper conversationMapper;
    private final CurrentUser currentUser;
    private final DomainContextInitializer domainContextInitializer;

    public FeedbackApplicationService(FeedbackMapper feedbackMapper,
                                      ConversationMapper conversationMapper,
                                      CurrentUser currentUser,
                                      DomainContextInitializer domainContextInitializer) {
        this.feedbackMapper = feedbackMapper;
        this.conversationMapper = conversationMapper;
        this.currentUser = currentUser;
        this.domainContextInitializer = domainContextInitializer;
    }

    /**
     * <p><b>方法职责：</b>对指定 turn 提交或更新当前用户的评分与纠正建议。</p>
     * <p><b>执行链路：</b>校验 turn 归属域 → 按 turnId+userId 查询 → insert 或 update。</p>
     * <p><b>异常兜底：</b>turn 不存在 {@link ClientException}。</p>
     * <p><b>返回含义：</b>{@link FeedbackView} 快照。</p>
     */
    @Transactional
    public FeedbackView submit(FeedbackSubmitRequest request) {
        domainContextInitializer.applyCurrentDomain();
        ConversationEntity turn = conversationMapper.selectOne(new LambdaQueryWrapper<ConversationEntity>()
                .eq(ConversationEntity::getDomainId, currentUser.domainId())
                .eq(ConversationEntity::getId, request.getTurnId()));
        if (turn == null) {
            throw new ClientException("Conversation turn not found");
        }
        FeedbackEntity entity = feedbackMapper.selectOne(new LambdaQueryWrapper<FeedbackEntity>()
                .eq(FeedbackEntity::getDomainId, currentUser.domainId())
                .eq(FeedbackEntity::getTurnId, request.getTurnId())
                .eq(FeedbackEntity::getUserId, currentUser.userId()));
        if (entity == null) {
            entity = new FeedbackEntity();
            entity.setDomainId(currentUser.domainId());
            entity.setTurnId(request.getTurnId());
            entity.setUserId(currentUser.userId());
            entity.setExtraJson("{}");
        }
        entity.setRating(request.getRating());
        entity.setCorrectionSuggestion(request.getCorrectionSuggestion());
        if (entity.getId() == null) {
            feedbackMapper.insert(entity);
        } else {
            feedbackMapper.updateById(entity);
        }
        return FeedbackView.builder()
                .feedbackId(entity.getId())
                .turnId(entity.getTurnId())
                .userId(entity.getUserId())
                .rating(entity.getRating())
                .correctionSuggestion(entity.getCorrectionSuggestion())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

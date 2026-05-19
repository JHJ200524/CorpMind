package org.nageoffer.corpmind.chatbff.application.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.nageoffer.corpmind.chatbff.application.support.CurrentUser;
import org.nageoffer.corpmind.chatbff.application.support.PageSupport;
import org.nageoffer.corpmind.chatbff.infrastructure.persistence.entity.ConversationEntity;
import org.nageoffer.corpmind.chatbff.infrastructure.persistence.entity.SessionEntity;
import org.nageoffer.corpmind.chatbff.infrastructure.persistence.mapper.ConversationMapper;
import org.nageoffer.corpmind.chatbff.infrastructure.persistence.mapper.SessionMapper;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.ConversationCreateRequest;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.ConversationView;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.MessageView;
import org.nageoffer.corpmind.convention.exception.ClientException;
import org.nageoffer.corpmind.convention.page.PageResponse;
import org.nageoffer.corpmind.user.config.DomainContextInitializer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 会话（Session）与历史消息查询应用服务；数据按 domainId + userId 隔离。
 */
@Service
public class ConversationApplicationService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_DELETED = "DELETED";

    private final SessionMapper sessionMapper;
    private final ConversationMapper conversationMapper;
    private final KnowledgeBaseApplicationService knowledgeBaseService;
    private final CurrentUser currentUser;
    private final DomainContextInitializer domainContextInitializer;

    public ConversationApplicationService(SessionMapper sessionMapper,
                                          ConversationMapper conversationMapper,
                                          KnowledgeBaseApplicationService knowledgeBaseService,
                                          CurrentUser currentUser,
                                          DomainContextInitializer domainContextInitializer) {
        this.sessionMapper = sessionMapper;
        this.conversationMapper = conversationMapper;
        this.knowledgeBaseService = knowledgeBaseService;
        this.currentUser = currentUser;
        this.domainContextInitializer = domainContextInitializer;
    }

    @Transactional(readOnly = true)
    public PageResponse<ConversationView> list(long page, long pageSize, Long kbId) {
        applyCurrentDomain();
        Page<SessionEntity> result = sessionMapper.selectPage(PageSupport.page(page, pageSize),
                scopedSessionQuery()
                        .eq(kbId != null, SessionEntity::getKbId, kbId)
                        .ne(SessionEntity::getStatus, STATUS_DELETED)
                        .orderByDesc(SessionEntity::getUpdatedAt));
        Page<ConversationView> converted = (Page<ConversationView>) result.convert(this::toView);
        return PageSupport.response(converted);
    }

    @Transactional
    public ConversationView create(ConversationCreateRequest request) {
        applyCurrentDomain();
        knowledgeBaseService.requireKnowledgeBase(request.getKbId());
        SessionEntity entity = new SessionEntity();
        entity.setDomainId(currentUser.domainId());
        entity.setUserId(currentUser.userId());
        entity.setKbId(request.getKbId());
        entity.setTitle(request.getTitle());
        entity.setStatus(STATUS_ACTIVE);
        entity.setContextWindow(12);
        entity.setLastTurnNo(0);
        sessionMapper.insert(entity);
        return toView(entity);
    }

    @Transactional(readOnly = true)
    public ConversationView get(Long sessionId) {
        applyCurrentDomain();
        return toView(requireSession(sessionId));
    }

    @Transactional
    public void softDelete(Long sessionId) {
        applyCurrentDomain();
        SessionEntity entity = requireSession(sessionId);
        entity.setStatus(STATUS_DELETED);
        sessionMapper.updateById(entity);
    }

    @Transactional(readOnly = true)
    public PageResponse<MessageView> messages(Long sessionId, long page, long pageSize) {
        applyCurrentDomain();
        requireSession(sessionId);
        Page<ConversationEntity> result = conversationMapper.selectPage(PageSupport.page(page, pageSize),
                scopedConversationQuery(sessionId).orderByAsc(ConversationEntity::getTurnNo));
        Page<MessageView> converted = (Page<MessageView>) result.convert(this::toMessageView);
        return PageSupport.response(converted);
    }

    /**
     * <p><b>方法职责：</b>校验会话存在且属于当前用户/域且未删除。</p>
     * <p><b>异常兜底：</b>未找到 → {@link ClientException}。</p>
     */
    public SessionEntity requireSession(Long sessionId) {
        SessionEntity entity = sessionMapper.selectOne(scopedSessionQuery().eq(SessionEntity::getId, sessionId));
        if (entity == null || STATUS_DELETED.equals(entity.getStatus())) {
            throw new ClientException("Conversation session not found");
        }
        return entity;
    }

    public SessionEntity requireSessionForKb(Long sessionId, Long kbId) {
        SessionEntity entity = requireSession(sessionId);
        if (!entity.getKbId().equals(kbId)) {
            throw new ClientException("Conversation session does not belong to the requested knowledge base");
        }
        return entity;
    }

    private LambdaQueryWrapper<SessionEntity> scopedSessionQuery() {
        return new LambdaQueryWrapper<SessionEntity>()
                .eq(SessionEntity::getDomainId, currentUser.domainId())
                .eq(SessionEntity::getUserId, currentUser.userId());
    }

    private LambdaQueryWrapper<ConversationEntity> scopedConversationQuery(Long sessionId) {
        return new LambdaQueryWrapper<ConversationEntity>()
                .eq(ConversationEntity::getDomainId, currentUser.domainId())
                .eq(ConversationEntity::getSessionId, sessionId);
    }

    private ConversationView toView(SessionEntity entity) {
        Long count = conversationMapper.selectCount(scopedConversationQuery(entity.getId()));
        return ConversationView.builder()
                .sessionId(entity.getId())
                .kbId(entity.getKbId())
                .userId(entity.getUserId())
                .title(entity.getTitle())
                .status(entity.getStatus())
                .messageCount(count.intValue())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private MessageView toMessageView(ConversationEntity entity) {
        return MessageView.builder()
                .turnId(entity.getId())
                .sessionId(entity.getSessionId())
                .turnNo(entity.getTurnNo())
                .userQuestion(entity.getUserQuestion())
                .assistantAnswer(entity.getAssistantAnswer())
                .referencesJson(entity.getReferencesJson())
                .tokenUsageJson(entity.getTokenUsageJson())
                .traceId(entity.getTraceId())
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private void applyCurrentDomain() {
        domainContextInitializer.applyCurrentDomain();
    }
}

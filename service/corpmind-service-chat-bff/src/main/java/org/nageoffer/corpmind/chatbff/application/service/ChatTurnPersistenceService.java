package org.nageoffer.corpmind.chatbff.application.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.nageoffer.corpmind.chatbff.application.support.CurrentUser;
import org.nageoffer.corpmind.chatbff.domain.model.ChatRuntimeCommand;
import org.nageoffer.corpmind.chatbff.infrastructure.persistence.entity.ConversationEntity;
import org.nageoffer.corpmind.chatbff.infrastructure.persistence.entity.SessionEntity;
import org.nageoffer.corpmind.chatbff.infrastructure.persistence.mapper.ConversationMapper;
import org.nageoffer.corpmind.chatbff.infrastructure.persistence.mapper.SessionMapper;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.ChatRequestPayload;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.ChatResponseView;
import org.nageoffer.corpmind.user.config.DomainContextInitializer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
public class ChatTurnPersistenceService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_PENDING = "PENDING";
    private static final String STATUS_STREAMING = "STREAMING";
    private static final String STATUS_COMPLETED = "COMPLETED";
    private static final String STATUS_FAILED = "FAILED";
    private static final String STATUS_CANCELLED = "CANCELLED";

    private final ConversationApplicationService conversationApplicationService;
    private final KnowledgeBaseApplicationService knowledgeBaseApplicationService;
    private final SessionMapper sessionMapper;
    private final ConversationMapper conversationMapper;
    private final CurrentUser currentUser;
    private final DomainContextInitializer domainContextInitializer;
    private final ObjectMapper objectMapper;

    public ChatTurnPersistenceService(ConversationApplicationService conversationApplicationService,
                                      KnowledgeBaseApplicationService knowledgeBaseApplicationService,
                                      SessionMapper sessionMapper,
                                      ConversationMapper conversationMapper,
                                      CurrentUser currentUser,
                                      DomainContextInitializer domainContextInitializer,
                                      ObjectMapper objectMapper) {
        this.conversationApplicationService = conversationApplicationService;
        this.knowledgeBaseApplicationService = knowledgeBaseApplicationService;
        this.sessionMapper = sessionMapper;
        this.conversationMapper = conversationMapper;
        this.currentUser = currentUser;
        this.domainContextInitializer = domainContextInitializer;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public PreparedTurn prepareTurn(ChatRequestPayload payload, boolean stream) {
        applyCurrentDomain();
        knowledgeBaseApplicationService.requireKnowledgeBase(payload.getKbId());
        SessionEntity session = payload.getSessionId() == null
                ? createSession(payload)
                : conversationApplicationService.requireSessionForKb(payload.getSessionId(), payload.getKbId());
        int nextTurnNo = session.getLastTurnNo() == null ? 1 : session.getLastTurnNo() + 1;
        session.setLastTurnNo(nextTurnNo);
        sessionMapper.updateById(session);

        ConversationEntity turn = new ConversationEntity();
        turn.setDomainId(currentUser.domainId());
        turn.setSessionId(session.getId());
        turn.setTurnNo(nextTurnNo);
        turn.setUserQuestion(payload.getQuery());
        turn.setReferencesJson("[]");
        turn.setTokenUsageJson("{}");
        turn.setTraceId(StringUtils.hasText(currentUser.requestId()) ? currentUser.requestId() : UUID.randomUUID().toString());
        turn.setStatus(stream ? STATUS_STREAMING : STATUS_PENDING);
        conversationMapper.insert(turn);

        ChatRuntimeCommand command = ChatRuntimeCommand.builder()
                .traceId(turn.getTraceId())
                .domainId(currentUser.domainId())
                .userId(currentUser.userId())
                .roles(List.copyOf(currentUser.roles()))
                .kbId(payload.getKbId())
                .sessionId(session.getId())
                .turnId(turn.getId())
                .query(payload.getQuery())
                .stream(stream)
                .topK(defaultInteger(payload.getTopK(), 10))
                .retrievalThreshold(defaultDouble(payload.getRetrievalThreshold(), 0.7D))
                .enableRewrite(defaultBoolean(payload.getEnableRewrite(), true))
                .enableRerank(defaultBoolean(payload.getEnableRerank(), true))
                .enableAgent(defaultBoolean(payload.getEnableAgent(), false))
                .build();
        return new PreparedTurn(session, turn, command);
    }

    @Transactional
    public void markCompleted(Long turnId, ChatResponseView response) {
        applyCurrentDomain();
        ConversationEntity update = new ConversationEntity();
        update.setId(turnId);
        update.setAssistantAnswer(response.getAnswer());
        update.setReferencesJson(toJson(response.getCitations()));
        update.setTokenUsageJson(toJson(response.getTokenUsage()));
        update.setTraceId(response.getTraceId());
        update.setStatus(STATUS_COMPLETED);
        conversationMapper.updateById(update);
    }

    @Transactional
    public void markCompleted(Long turnId, String traceId, String answer, List<Object> citations) {
        applyCurrentDomain();
        ConversationEntity update = new ConversationEntity();
        update.setId(turnId);
        update.setAssistantAnswer(answer);
        update.setReferencesJson(toJson(citations));
        update.setTraceId(traceId);
        update.setStatus(STATUS_COMPLETED);
        conversationMapper.updateById(update);
    }

    @Transactional
    public void markFailed(Long turnId, String traceId, String message) {
        applyCurrentDomain();
        ConversationEntity update = new ConversationEntity();
        update.setId(turnId);
        update.setTraceId(traceId);
        update.setTokenUsageJson(toJson(Map.of("error", message == null ? "" : message)));
        update.setStatus(STATUS_FAILED);
        conversationMapper.updateById(update);
    }

    @Transactional
    public void markCancelled(Long turnId, String traceId, String answer, List<Object> citations) {
        applyCurrentDomain();
        ConversationEntity update = new ConversationEntity();
        update.setId(turnId);
        update.setTraceId(traceId);
        update.setAssistantAnswer(answer);
        update.setReferencesJson(toJson(citations));
        update.setStatus(STATUS_CANCELLED);
        conversationMapper.updateById(update);
    }

    private SessionEntity createSession(ChatRequestPayload payload) {
        SessionEntity session = new SessionEntity();
        session.setDomainId(currentUser.domainId());
        session.setUserId(currentUser.userId());
        session.setKbId(payload.getKbId());
        session.setTitle(payload.getQuery().length() > 40 ? payload.getQuery().substring(0, 40) : payload.getQuery());
        session.setStatus(STATUS_ACTIVE);
        session.setContextWindow(12);
        session.setLastTurnNo(0);
        sessionMapper.insert(session);
        return session;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            return "{}";
        }
    }

    private Integer defaultInteger(Integer value, Integer fallback) {
        return value == null ? fallback : value;
    }

    private Double defaultDouble(Double value, Double fallback) {
        return value == null ? fallback : value;
    }

    private Boolean defaultBoolean(Boolean value, Boolean fallback) {
        return value == null ? fallback : value;
    }

    private void applyCurrentDomain() {
        domainContextInitializer.applyCurrentDomain();
    }

    public record PreparedTurn(SessionEntity session, ConversationEntity turn, ChatRuntimeCommand command) {
    }
}

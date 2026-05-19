package org.nageoffer.corpmind.chatbff.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.nageoffer.corpmind.chatbff.application.support.CurrentUser;
import org.nageoffer.corpmind.chatbff.infrastructure.persistence.entity.ConversationEntity;
import org.nageoffer.corpmind.chatbff.infrastructure.persistence.entity.KnowledgeBaseEntity;
import org.nageoffer.corpmind.chatbff.infrastructure.persistence.entity.SessionEntity;
import org.nageoffer.corpmind.chatbff.infrastructure.persistence.mapper.ConversationMapper;
import org.nageoffer.corpmind.chatbff.infrastructure.persistence.mapper.SessionMapper;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.ChatRequestPayload;
import org.nageoffer.corpmind.user.config.DomainContextInitializer;

class ChatTurnPersistenceServiceTest {

    @Test
    void shouldPrepareStreamingTurnInsideDomainScopedTransaction() {
        ConversationApplicationService conversationApplicationService = mock(ConversationApplicationService.class);
        KnowledgeBaseApplicationService knowledgeBaseApplicationService = mock(KnowledgeBaseApplicationService.class);
        SessionMapper sessionMapper = mock(SessionMapper.class);
        ConversationMapper conversationMapper = mock(ConversationMapper.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        DomainContextInitializer domainContextInitializer = mock(DomainContextInitializer.class);

        when(currentUser.domainId()).thenReturn(1L);
        when(currentUser.userId()).thenReturn(2L);
        when(currentUser.roles()).thenReturn(Set.of("USER"));
        when(currentUser.requestId()).thenReturn("trace-1");
        KnowledgeBaseEntity knowledgeBase = new KnowledgeBaseEntity();
        knowledgeBase.setId(7L);
        knowledgeBase.setStatus("ACTIVE");
        when(knowledgeBaseApplicationService.requireKnowledgeBase(7L)).thenReturn(knowledgeBase);
        doAnswer(invocation -> {
            SessionEntity entity = invocation.getArgument(0);
            entity.setId(11L);
            return 1;
        }).when(sessionMapper).insert(any(SessionEntity.class));
        doAnswer(invocation -> {
            ConversationEntity entity = invocation.getArgument(0);
            entity.setId(22L);
            return 1;
        }).when(conversationMapper).insert(any(ConversationEntity.class));

        ChatTurnPersistenceService service = new ChatTurnPersistenceService(
                conversationApplicationService,
                knowledgeBaseApplicationService,
                sessionMapper,
                conversationMapper,
                currentUser,
                domainContextInitializer,
                new ObjectMapper());

        ChatRequestPayload payload = new ChatRequestPayload();
        payload.setKbId(7L);
        payload.setQuery("What is CorpMind?");

        ChatTurnPersistenceService.PreparedTurn result = service.prepareTurn(payload, true);

        assertThat(result.session().getId()).isEqualTo(11L);
        assertThat(result.turn().getId()).isEqualTo(22L);
        assertThat(result.turn().getStatus()).isEqualTo("STREAMING");
        assertThat(result.command().getTraceId()).isEqualTo("trace-1");
        verify(domainContextInitializer).applyCurrentDomain();
        verify(sessionMapper).updateById(result.session());
    }
}

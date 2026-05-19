package org.nageoffer.corpmind.ingestionorch.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.nageoffer.corpmind.convention.exception.ClientException;
import org.nageoffer.corpmind.ingestionorch.application.support.CurrentUser;
import org.nageoffer.corpmind.ingestionorch.config.IngestionOrchProperties;
import org.nageoffer.corpmind.ingestionorch.infrastructure.persistence.entity.DocumentMetaEntity;
import org.nageoffer.corpmind.ingestionorch.infrastructure.persistence.entity.IngestionTaskEntity;
import org.nageoffer.corpmind.ingestionorch.infrastructure.persistence.entity.KnowledgeBaseEntity;
import org.nageoffer.corpmind.ingestionorch.infrastructure.persistence.mapper.DocumentMetaMapper;
import org.nageoffer.corpmind.ingestionorch.infrastructure.persistence.mapper.IngestionTaskMapper;
import org.nageoffer.corpmind.ingestionorch.infrastructure.persistence.mapper.KnowledgeBaseMapper;
import org.nageoffer.corpmind.ingestionorch.infrastructure.storage.DocumentObjectStorage;
import org.nageoffer.corpmind.ingestionorch.infrastructure.stream.IngestionTaskMessage;
import org.nageoffer.corpmind.ingestionorch.infrastructure.stream.IngestionTaskStreamPublisher;
import org.nageoffer.corpmind.ingestionorch.interfaces.rest.dto.IngestionTaskView;
import org.nageoffer.corpmind.user.config.DomainContextInitializer;
import org.springframework.mock.web.MockMultipartFile;

class IngestionOrchApplicationServiceTest {

    @Test
    void shouldUploadDocumentCreateTaskAndPublishStreamMessage() throws IOException {
        KnowledgeBaseMapper knowledgeBaseMapper = mock(KnowledgeBaseMapper.class);
        DocumentMetaMapper documentMetaMapper = mock(DocumentMetaMapper.class);
        IngestionTaskMapper ingestionTaskMapper = mock(IngestionTaskMapper.class);
        DocumentObjectStorage documentObjectStorage = mock(DocumentObjectStorage.class);
        IngestionTaskStreamPublisher streamPublisher = mock(IngestionTaskStreamPublisher.class);
        DomainContextInitializer domainContextInitializer = mock(DomainContextInitializer.class);
        CurrentUser currentUser = mock(CurrentUser.class);
        IngestionOrchProperties properties = new IngestionOrchProperties();
        properties.setBucket("test-bucket");

        KnowledgeBaseEntity knowledgeBase = new KnowledgeBaseEntity();
        knowledgeBase.setId(7L);
        knowledgeBase.setStatus("ACTIVE");
        when(knowledgeBaseMapper.selectOne(any())).thenReturn(knowledgeBase);
        when(currentUser.domainId()).thenReturn(1L);
        doNothing().when(documentObjectStorage).put(any(), any(), any());
        doAnswer(invocation -> {
            DocumentMetaEntity entity = invocation.getArgument(0);
            entity.setId(101L);
            entity.setCreatedAt(LocalDateTime.of(2026, 5, 18, 16, 0));
            return 1;
        }).when(documentMetaMapper).insert(any(DocumentMetaEntity.class));
        doAnswer(invocation -> {
            IngestionTaskEntity entity = invocation.getArgument(0);
            entity.setId(202L);
            entity.setCreatedAt(LocalDateTime.of(2026, 5, 18, 16, 1));
            return 1;
        }).when(ingestionTaskMapper).insert(any(IngestionTaskEntity.class));

        IngestionOrchApplicationService service = new IngestionOrchApplicationService(
                knowledgeBaseMapper,
                documentMetaMapper,
                ingestionTaskMapper,
                documentObjectStorage,
                streamPublisher,
                domainContextInitializer,
                currentUser,
                properties);

        MockMultipartFile file = new MockMultipartFile("file", "guide.pdf", "application/pdf", "hello".getBytes());
        IngestionTaskView result = service.upload(7L, file);

        assertThat(result.getTaskId()).isEqualTo(202L);
        assertThat(result.getDocumentId()).isEqualTo(101L);
        assertThat(result.getStatus()).isEqualTo("PENDING");
        verify(domainContextInitializer).applyCurrentDomain();
        verify(documentObjectStorage).put("test-bucket", result.getObjectKey(), file);
        verify(streamPublisher).publish(any(IngestionTaskMessage.class));
    }

    @Test
    void shouldRejectUploadWhenKnowledgeBaseDoesNotExist() {
        IngestionOrchApplicationService service = new IngestionOrchApplicationService(
                mock(KnowledgeBaseMapper.class),
                mock(DocumentMetaMapper.class),
                mock(IngestionTaskMapper.class),
                mock(DocumentObjectStorage.class),
                mock(IngestionTaskStreamPublisher.class),
                mock(DomainContextInitializer.class),
                currentUser(),
                new IngestionOrchProperties());

        assertThatThrownBy(() -> service.upload(7L, new MockMultipartFile("file", "a.txt", "text/plain", "x".getBytes())))
                .isInstanceOf(ClientException.class)
                .hasMessageContaining("Knowledge base not found");
    }

    @Test
    void shouldCancelPendingTask() {
        KnowledgeBaseMapper knowledgeBaseMapper = mock(KnowledgeBaseMapper.class);
        DocumentMetaMapper documentMetaMapper = mock(DocumentMetaMapper.class);
        IngestionTaskMapper ingestionTaskMapper = mock(IngestionTaskMapper.class);
        DocumentObjectStorage documentObjectStorage = mock(DocumentObjectStorage.class);
        IngestionTaskStreamPublisher streamPublisher = mock(IngestionTaskStreamPublisher.class);
        DomainContextInitializer domainContextInitializer = mock(DomainContextInitializer.class);
        CurrentUser currentUser = currentUser();

        IngestionTaskEntity entity = new IngestionTaskEntity();
        entity.setId(22L);
        entity.setStatus("PENDING");
        when(ingestionTaskMapper.selectOne(any())).thenReturn(entity);

        IngestionOrchApplicationService service = new IngestionOrchApplicationService(
                knowledgeBaseMapper,
                documentMetaMapper,
                ingestionTaskMapper,
                documentObjectStorage,
                streamPublisher,
                domainContextInitializer,
                currentUser,
                new IngestionOrchProperties());

        service.cancel(22L);

        assertThat(entity.getStatus()).isEqualTo("CANCELLED");
        verify(ingestionTaskMapper).updateById(entity);
    }

    @Test
    void shouldRejectCancellingNonPendingTask() {
        IngestionTaskMapper ingestionTaskMapper = mock(IngestionTaskMapper.class);
        IngestionTaskEntity entity = new IngestionTaskEntity();
        entity.setId(22L);
        entity.setStatus("RUNNING");
        when(ingestionTaskMapper.selectOne(any())).thenReturn(entity);

        IngestionOrchApplicationService service = new IngestionOrchApplicationService(
                mock(KnowledgeBaseMapper.class),
                mock(DocumentMetaMapper.class),
                ingestionTaskMapper,
                mock(DocumentObjectStorage.class),
                mock(IngestionTaskStreamPublisher.class),
                mock(DomainContextInitializer.class),
                currentUser(),
                new IngestionOrchProperties());

        assertThatThrownBy(() -> service.cancel(22L))
                .isInstanceOf(ClientException.class)
                .hasMessageContaining("Only PENDING ingestion tasks can be cancelled");
        verify(ingestionTaskMapper, never()).updateById(any(IngestionTaskEntity.class));
    }

    private CurrentUser currentUser() {
        CurrentUser currentUser = mock(CurrentUser.class);
        when(currentUser.domainId()).thenReturn(1L);
        when(currentUser.userId()).thenReturn(2L);
        return currentUser;
    }
}

package org.nageoffer.corpmind.chatbff.service.impl;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.nageoffer.corpmind.chatbff.client.IngestionOrchClient;
import org.nageoffer.corpmind.chatbff.model.request.KnowledgeBaseCreateRequest;
import org.nageoffer.corpmind.chatbff.model.response.KnowledgeBaseResponse;
import org.nageoffer.corpmind.chatbff.service.KnowledgeBaseService;
import org.springframework.stereotype.Service;

/**
 * {@link KnowledgeBaseService} 桩实现：维护内存递增 ID，并通过 {@link IngestionOrchClient} 通知下游。
 */
@Service
public class KnowledgeBaseServiceImpl implements KnowledgeBaseService {

    private static final AtomicLong ID_SEQUENCE = new AtomicLong(1L);

    private final IngestionOrchClient ingestionOrchClient;

    public KnowledgeBaseServiceImpl(IngestionOrchClient ingestionOrchClient) {
        this.ingestionOrchClient = ingestionOrchClient;
    }

    @Override
    public List<KnowledgeBaseResponse> list() {
        return List.of();
    }

    @Override
    public KnowledgeBaseResponse create(KnowledgeBaseCreateRequest request) {
        KnowledgeBaseResponse response = KnowledgeBaseResponse.builder()
                .id(ID_SEQUENCE.getAndIncrement())
                .code(request.getCode())
                .name(request.getName())
                .description(request.getDescription())
                .chunkStrategy(request.getChunkStrategy())
                .chunkSize(request.getChunkSize())
                .chunkOverlap(request.getChunkOverlap())
                .build();
        ingestionOrchClient.notifyKnowledgeBaseUpdated(response.getId()).subscribe();
        return response;
    }
}

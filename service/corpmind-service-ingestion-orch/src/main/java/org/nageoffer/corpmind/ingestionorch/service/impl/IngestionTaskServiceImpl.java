package org.nageoffer.corpmind.ingestionorch.service.impl;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.nageoffer.corpmind.ingestionorch.config.IngestionOrchProperties;
import org.nageoffer.corpmind.ingestionorch.integration.RedisStreamTaskPublisher;
import org.nageoffer.corpmind.ingestionorch.model.message.IngestionTaskMessage;
import org.nageoffer.corpmind.ingestionorch.model.request.IngestionTaskCreateRequest;
import org.nageoffer.corpmind.ingestionorch.model.response.IngestionTaskResponse;
import org.nageoffer.corpmind.ingestionorch.model.response.UploadAcceptedResponse;
import org.nageoffer.corpmind.ingestionorch.service.IngestionTaskService;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * {@link IngestionTaskService} 桩实现：内存递增任务 ID，发布 {@link IngestionTaskMessage} 至 Redis Stream（待接线）。
 */
@Service
public class IngestionTaskServiceImpl implements IngestionTaskService {

    private static final AtomicLong ID_SEQUENCE = new AtomicLong(1L);

    private final RedisStreamTaskPublisher redisStreamTaskPublisher;

    private final IngestionOrchProperties properties;

    public IngestionTaskServiceImpl(RedisStreamTaskPublisher redisStreamTaskPublisher,
                                    IngestionOrchProperties properties) {
        this.redisStreamTaskPublisher = redisStreamTaskPublisher;
        this.properties = properties;
    }

    @Override
    public IngestionTaskResponse createTask(IngestionTaskCreateRequest request) {
        long taskId = ID_SEQUENCE.getAndIncrement();
        redisStreamTaskPublisher.publish(IngestionTaskMessage.builder()
                .taskId(taskId)
                .kbId(request.getKbId())
                .documentId(request.getDocumentId())
                .objectKey(request.getObjectKey())
                .sourceName(request.getSourceName())
                .documentType(request.getDocumentType())
                .build());
        return IngestionTaskResponse.builder()
                .taskId(taskId)
                .status("PENDING")
                .progress(0)
                .message("Task accepted by Ingestion-Orch skeleton.")
                .build();
    }

    @Override
    public IngestionTaskResponse getTask(Long taskId) {
        return IngestionTaskResponse.builder()
                .taskId(taskId)
                .status("PENDING")
                .progress(0)
                .message("Task lookup is stubbed until persistence is wired.")
                .build();
    }

    @Override
    public UploadAcceptedResponse acceptUpload(Long kbId, MultipartFile file) {
        long taskId = ID_SEQUENCE.getAndIncrement();
        String objectKey = kbId + "/" + UUID.randomUUID() + "-" + file.getOriginalFilename();
        return UploadAcceptedResponse.builder()
                .taskId(taskId)
                .fileName(file.getOriginalFilename())
                .objectKey(objectKey)
                .bucket(properties.getBucket())
                .status("UPLOADED_PENDING_TASK")
                .build();
    }
}

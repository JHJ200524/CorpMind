package org.nageoffer.corpmind.ingestionorch.infrastructure.stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.nageoffer.corpmind.ingestionorch.config.IngestionOrchProperties;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.core.StreamOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

class RedisStreamIngestionTaskPublisherTest {

    @Test
    void shouldPublishRequiredStreamFields() {
        StringRedisTemplate stringRedisTemplate = mock(StringRedisTemplate.class);
        @SuppressWarnings("rawtypes")
        StreamOperations streamOperations = mock(StreamOperations.class);
        when(stringRedisTemplate.opsForStream()).thenReturn(streamOperations);
        IngestionOrchProperties properties = new IngestionOrchProperties();
        properties.setStreamKey("corpmind:ingestion:test");
        RedisStreamIngestionTaskPublisher publisher = new RedisStreamIngestionTaskPublisher(stringRedisTemplate, properties);

        IngestionTaskMessage message = IngestionTaskMessage.builder()
                .taskId(1L)
                .domainId(2L)
                .kbId(3L)
                .documentId(4L)
                .sourceName("guide.pdf")
                .objectKey("obj")
                .documentType("pdf")
                .traceId("trace-1")
                .createdAt(LocalDateTime.of(2026, 5, 18, 16, 0))
                .build();

        publisher.publish(message);

        assertThat(publisher.toBody(message))
                .containsEntry("task_id", "1")
                .containsEntry("domain_id", "2")
                .containsEntry("kb_id", "3")
                .containsEntry("document_id", "4")
                .containsEntry("source_name", "guide.pdf")
                .containsEntry("object_key", "obj")
                .containsEntry("document_type", "pdf")
                .containsEntry("trace_id", "trace-1");
        verify(streamOperations).add(any(MapRecord.class));
    }
}

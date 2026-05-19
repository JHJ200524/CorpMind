package org.nageoffer.corpmind.outbox.support;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import org.nageoffer.corpmind.observability.CurrentRequestMetadata;
import org.nageoffer.corpmind.outbox.core.OutboxEventPublisher;
import org.nageoffer.corpmind.outbox.core.OutboxMessage;
import org.nageoffer.corpmind.outbox.core.OutboxStatus;
import org.nageoffer.corpmind.outbox.entity.OutboxEventEntity;
import org.nageoffer.corpmind.outbox.mapper.CorpmindOutboxMapper;

/**
 * 默认 {@link OutboxEventPublisher}：将消息插入 {@code t_outbox_event}，状态 PENDING。
 */
public class MybatisOutboxEventPublisher implements OutboxEventPublisher {

    private final CorpmindOutboxMapper mapper;
    private final ObjectMapper objectMapper;

    public MybatisOutboxEventPublisher(CorpmindOutboxMapper mapper, ObjectMapper objectMapper) {
        this.mapper = mapper;
        this.objectMapper = objectMapper;
    }

    /** {@inheritDoc} */
    @Override
    public Long publish(OutboxMessage message) {
        OutboxEventEntity entity = new OutboxEventEntity();
        entity.setDomainId(message.domainId());
        entity.setTopic(message.topic());
        entity.setEventType(message.eventType());
        entity.setAggregateType(message.aggregateType());
        entity.setAggregateId(message.aggregateId());
        entity.setPayloadJson(writePayload(message.payload()));
        entity.setStatus(OutboxStatus.PENDING.name());
        entity.setRetryCount(0);
        entity.setNextRetryAt(LocalDateTime.now());
        entity.setTraceId(CurrentRequestMetadata.requestId());
        mapper.insert(entity);
        return entity.getId();
    }

    /** 载荷序列化为 JSON 字符串。 */
    private String writePayload(Object payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("failed to serialize outbox payload", exception);
        }
    }
}

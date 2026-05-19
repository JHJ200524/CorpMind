package org.nageoffer.corpmind.outbox.core;

import lombok.Builder;

/**
 * 待写入出站表的业务消息描述。
 *
 * @param domainId       租户 ID
 * @param topic          消息主题
 * @param eventType      事件类型
 * @param aggregateType  聚合根类型
 * @param aggregateId    聚合根 ID
 * @param payload        可序列化为 JSON 的载荷
 */
@Builder
public record OutboxMessage(
        Long domainId,
        String topic,
        String eventType,
        String aggregateType,
        String aggregateId,
        Object payload
) {
}

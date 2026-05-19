package org.nageoffer.corpmind.outbox.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.nageoffer.corpmind.data.entity.BaseEntity;

/**
 * 事务外盒（Outbox）事件实体，对应表 {@code t_outbox_event}。
 */
@Data
@TableName("t_outbox_event")
@EqualsAndHashCode(callSuper = true)
public class OutboxEventEntity extends BaseEntity {

    /** 消息主题或队列名。 */
    private String topic;

    /** 事件类型。 */
    @TableField("event_type")
    private String eventType;

    /** 聚合根类型。 */
    @TableField("aggregate_type")
    private String aggregateType;

    /** 聚合根业务 ID。 */
    @TableField("aggregate_id")
    private String aggregateId;

    /** 事件体 JSON。 */
    @TableField("payload_json")
    private String payloadJson;

    /** 投递状态，见 {@link org.nageoffer.corpmind.outbox.core.OutboxStatus}。 */
    private String status;

    /** 已重试次数。 */
    @TableField("retry_count")
    private Integer retryCount;

    /** 下次重试时间。 */
    @TableField("next_retry_at")
    private LocalDateTime nextRetryAt;

    /** 关联链路 ID。 */
    @TableField("trace_id")
    private String traceId;
}

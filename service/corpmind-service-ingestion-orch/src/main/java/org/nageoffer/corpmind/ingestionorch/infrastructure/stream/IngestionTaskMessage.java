package org.nageoffer.corpmind.ingestionorch.infrastructure.stream;

import java.time.LocalDateTime;
import lombok.Builder;
import lombok.Value;

/**
 * 投递到 Stream 的入库任务消息体：字段名与 Redis Hash 键保持一致，供 Worker 反序列化。
 */
@Value
@Builder
public class IngestionTaskMessage {
    /** 任务主键，对应 {@code ingestion_tasks.id}。 */
    Long taskId;
    /** 租户域 ID，与数据行一致。 */
    Long domainId;
    /** 知识库 ID。 */
    Long kbId;
    /** 文档元数据主键。 */
    Long documentId;
    /** 原始文件名。 */
    String sourceName;
    /** 对象存储键。 */
    String objectKey;
    /** 文档类型 / 扩展名。 */
    String documentType;
    /** 请求级 Trace / Request ID，便于全链路排查。 */
    String traceId;
    /** 任务创建时间（与库表一致，ISO-8601 字符串写入 Stream）。 */
    LocalDateTime createdAt;
}

package org.nageoffer.corpmind.ingestionorch.model.message;

import lombok.Builder;
import lombok.Data;

/**
 * 投递至 Redis Stream / 消息队列的入库任务载荷 DTO。
 * <p>
 * 字段与 {@link org.nageoffer.corpmind.ingestionorch.dal.entity.IngestionTaskEntity} 核心维度对齐，
 * 供下游 Worker 无状态消费。
 * </p>
 */
@Data
@Builder
public class IngestionTaskMessage {

    /** 编排任务 ID，与 API 返回的 taskId 一致。 */
    private Long taskId;

    /** 目标知识库 ID。 */
    private Long kbId;

    /** 预关联的文档 ID（可选）。 */
    private Long documentId;

    /** 对象存储中的源文件键。 */
    private String objectKey;

    /** 原始文件名或展示名。 */
    private String sourceName;

    /** 文档类型，用于选择解析管线。 */
    private String documentType;
}

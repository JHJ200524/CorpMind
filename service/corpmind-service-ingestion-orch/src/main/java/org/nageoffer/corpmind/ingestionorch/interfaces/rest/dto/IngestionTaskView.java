package org.nageoffer.corpmind.ingestionorch.interfaces.rest.dto;

import java.time.LocalDateTime;
import lombok.Builder;
import lombok.Data;

/**
 * 入库任务对外展示 DTO：与 {@code ingestion_tasks} 核心字段对齐，供列表与详情接口序列化。
 */
@Data
@Builder
public class IngestionTaskView {
    /** 任务主键。 */
    private Long taskId;
    /** 所属知识库 ID。 */
    private Long kbId;
    /** 关联文档元数据主键。 */
    private Long documentId;
    /** 用户可见的原始文件名。 */
    private String sourceName;
    /** 对象存储中的键（路径）。 */
    private String objectKey;
    /** 文档类型 / 扩展名小写。 */
    private String documentType;
    /** 任务生命周期状态，如 PENDING、CANCELLED。 */
    private String status;
    /** 进度百分比 0–100，由 Worker 回写。 */
    private Integer progress;
    /** 失败时的可读错误信息。 */
    private String errorMessage;
    /** 任务创建时间。 */
    private LocalDateTime createdAt;
    /** 任务最后更新时间。 */
    private LocalDateTime updatedAt;
    /** Worker 开始处理时间。 */
    private LocalDateTime startedAt;
    /** 任务结束（成功或终态）时间。 */
    private LocalDateTime finishedAt;
}

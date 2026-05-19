package org.nageoffer.corpmind.ingestionorch.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.nageoffer.corpmind.data.entity.BaseEntity;

/**
 * 入库任务表 {@code ingestion_tasks} 映射。
 * <p>继承 {@link BaseEntity}：主键、{@code domain_id}、创建/更新时间由框架填充。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ingestion_tasks")
public class IngestionTaskEntity extends BaseEntity {

    /** 目标知识库 ID。 */
    @TableField("kb_id")
    private Long kbId;

    /** 关联 {@code documents_meta.id}。 */
    @TableField("document_id")
    private Long documentId;

    /** 展示用原始文件名。 */
    private String sourceName;

    /** MinIO 等对象存储中的对象键。 */
    private String objectKey;

    /** 文件扩展名或类型标识。 */
    private String documentType;

    /** 任务状态：如 PENDING、RUNNING、SUCCESS、FAILED、CANCELLED。 */
    private String status;

    /** 处理进度 0–100。 */
    private Integer progress;

    /** 失败原因或下游错误摘要。 */
    @TableField("error_message")
    private String errorMessage;

    /** Worker 扩展用 JSON 负载。 */
    private String payload;

    /** Worker 实际开始处理的时间。 */
    @TableField("started_at")
    private LocalDateTime startedAt;

    /** 任务进入终态的时间。 */
    @TableField("finished_at")
    private LocalDateTime finishedAt;
}

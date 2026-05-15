package org.nageoffer.corpmind.ingestionorch.dal.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 入库任务表 {@code ingestion_tasks} 的 ORM 实体。
 * <p>
 * 描述一次文档从对象存储到可检索知识库的全链路编排状态（待接入持久化后由 Service 读写）。
 * </p>
 */
@Data
@TableName("ingestion_tasks")
@EqualsAndHashCode(callSuper = true)
public class IngestionTaskEntity extends BaseEntity {

    /** 目标知识库主键，列名 {@code kb_id}。 */
    @TableField("kb_id")
    private Long kbId;

    /** 关联文档主键（若上传阶段已预建文档行），列名 {@code document_id}。 */
    @TableField("document_id")
    private Long documentId;

    /** 原始文件名或业务侧展示名。 */
    private String sourceName;

    /** MinIO/S3 对象键，Worker 据此拉取源文件。 */
    private String objectKey;

    /** 文档类型/ MIME 分类（如 pdf、docx），供解析器路由。 */
    private String documentType;

    /** 任务生命周期状态（如 PENDING、RUNNING、SUCCEEDED、FAILED）。 */
    private String status;

    /** 进度百分比 0–100，供前端轮询展示。 */
    private Integer progress;

    /** 失败时的可读错误信息。 */
    private String errorMessage;

    /** 扩展 JSON 或编排上下文快照（可选）。 */
    private String payload;

    /** 下游 Worker 开始处理的时刻。 */
    private LocalDateTime startedAt;

    /** 任务终态（成功或失败）的时刻。 */
    private LocalDateTime finishedAt;
}

package org.nageoffer.corpmind.ingestionorch.dal.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 入库任务表 {@code ingestion_tasks} 映射。 */
@Data
@TableName("ingestion_tasks")
@EqualsAndHashCode(callSuper = true)
public class IngestionTaskEntity extends BaseEntity {

    @TableField("kb_id")
    private Long kbId;

    @TableField("document_id")
    private Long documentId;

    private String sourceName;

    private String objectKey;

    private String documentType;

    private String status;

    private Integer progress;

    private String errorMessage;

    private String payload;

    private LocalDateTime startedAt;

    private LocalDateTime finishedAt;
}

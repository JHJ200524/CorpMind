package org.nageoffer.corpmind.chatbff.dal.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 文档元数据表 {@code documents_meta} 映射（解析/索引状态等）。 */
@Data
@TableName("documents_meta")
@EqualsAndHashCode(callSuper = true)
public class DocumentMetaEntity extends BaseEntity {

    @TableField("kb_id")
    private Long kbId;

    private String sourceName;

    private String objectKey;

    private String fileType;

    private String parseStatus;

    private String indexStatus;

    private String previewSummary;

    private String metadataJson;
}

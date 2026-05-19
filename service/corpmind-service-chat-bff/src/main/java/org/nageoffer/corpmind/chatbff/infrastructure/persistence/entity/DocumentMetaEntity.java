package org.nageoffer.corpmind.chatbff.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.nageoffer.corpmind.data.entity.BaseEntity;

/**
 * 知识库文档元数据实体，对应表 {@code documents_meta}。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("documents_meta")
public class DocumentMetaEntity extends BaseEntity {

    /** 所属知识库 ID。 */
    @TableField("kb_id")
    private Long kbId;

    /** 原始文件名或来源名。 */
    @TableField("source_name")
    private String sourceName;

    /** 对象存储键。 */
    @TableField("object_key")
    private String objectKey;

    /** 文件 MIME/扩展类型。 */
    @TableField("file_type")
    private String fileType;

    /** 文件大小（字节）。 */
    @TableField("file_size")
    private Long fileSize;

    /** 解析流水线状态。 */
    @TableField("parse_status")
    private String parseStatus;

    /** 向量索引状态。 */
    @TableField("index_status")
    private String indexStatus;

    /** 逻辑删除/业务状态。 */
    private String status;

    /** 预览摘要文本。 */
    @TableField("preview_summary")
    private String previewSummary;

    /** 预览扩展元数据 JSON。 */
    @TableField("preview_meta")
    private String previewMeta;

    /** 业务扩展元数据 JSON。 */
    @TableField("metadata_json")
    private String metadataJson;
}

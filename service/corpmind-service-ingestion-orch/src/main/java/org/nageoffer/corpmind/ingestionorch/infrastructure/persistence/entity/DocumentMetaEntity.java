package org.nageoffer.corpmind.ingestionorch.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.nageoffer.corpmind.data.entity.BaseEntity;

/**
 * 文档元数据表 {@code documents_meta} 映射：描述已上传文件的存储位置与解析/索引状态。
 * <p>继承 {@link BaseEntity}：主键、{@code domain_id}、审计时间由框架维护。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("documents_meta")
public class DocumentMetaEntity extends BaseEntity {

    /** 所属知识库 ID。 */
    @TableField("kb_id")
    private Long kbId;

    /** 用户侧文件名。 */
    @TableField("source_name")
    private String sourceName;

    /** 对象存储对象键。 */
    @TableField("object_key")
    private String objectKey;

    /** 文件类型 / 扩展名。 */
    @TableField("file_type")
    private String fileType;

    /** 字节大小。 */
    @TableField("file_size")
    private Long fileSize;

    /** 解析流水线状态。 */
    @TableField("parse_status")
    private String parseStatus;

    /** 向量索引状态。 */
    @TableField("index_status")
    private String indexStatus;

    /** 逻辑状态：如 ACTIVE。 */
    private String status;

    /** 预览文本摘要（可选）。 */
    @TableField("preview_summary")
    private String previewSummary;

    /** 预览结构化信息 JSON。 */
    @TableField("preview_meta")
    private String previewMeta;

    /** 业务自定义元数据 JSON。 */
    @TableField("metadata_json")
    private String metadataJson;
}

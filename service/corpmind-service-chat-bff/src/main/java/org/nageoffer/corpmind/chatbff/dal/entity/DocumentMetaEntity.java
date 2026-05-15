package org.nageoffer.corpmind.chatbff.dal.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 文档元数据表 {@code documents_meta}。
 * <p>描述知识库下每个源文件的存储位置、解析与向量索引状态；二进制内容由对象存储持有。
 */
@Data
@TableName("documents_meta")
@EqualsAndHashCode(callSuper = true)
public class DocumentMetaEntity extends BaseEntity {

    /** 所属知识库 ID，列名 {@code kb_id}。 */
    @TableField("kb_id")
    private Long kbId;

    /** 原始文件名或业务展示名。 */
    private String sourceName;

    /** 对象存储键（如 OSS/S3 path），供 Ingestion 拉取。 */
    private String objectKey;

    /** 文件类型：pdf、docx、md 等。 */
    private String fileType;

    /** 解析状态：PENDING、PARSING、PARSED、FAILED 等。 */
    private String parseStatus;

    /** 向量索引状态：PENDING、INDEXING、INDEXED、FAILED 等。 */
    private String indexStatus;

    /** 解析后的短摘要，用于列表预览。 */
    private String previewSummary;

    /** 页数、作者、上传者等扩展元数据 JSON。 */
    private String metadataJson;
}

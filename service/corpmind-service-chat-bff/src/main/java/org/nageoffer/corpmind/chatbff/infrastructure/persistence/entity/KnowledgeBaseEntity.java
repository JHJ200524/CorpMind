package org.nageoffer.corpmind.chatbff.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.nageoffer.corpmind.data.entity.BaseEntity;

/**
 * 知识库元数据实体，对应表 {@code knowledge_bases}。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("knowledge_bases")
public class KnowledgeBaseEntity extends BaseEntity {

    /** 租户内唯一编码。 */
    private String code;

    /** 展示名称。 */
    private String name;

    /** 描述。 */
    private String description;

    /** 可见性：PRIVATE / DOMAIN 等。 */
    private String visibility;

    /** 分块策略标识。 */
    @TableField("chunk_strategy")
    private String chunkStrategy;

    /** 分块大小（token/字符，依策略）。 */
    @TableField("chunk_size")
    private Integer chunkSize;

    /** 分块重叠长度。 */
    @TableField("chunk_overlap")
    private Integer chunkOverlap;

    /** 分块扩展配置 JSON。 */
    @TableField("chunk_config")
    private String chunkConfig;

    /** 向量模型名称。 */
    @TableField("embedding_model")
    private String embeddingModel;

    /** 检索参数配置 JSON。 */
    @TableField("retrieval_config")
    private String retrievalConfig;

    /** 状态：ACTIVE / DELETED 等。 */
    private String status;
}

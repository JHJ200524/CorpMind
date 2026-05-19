package org.nageoffer.corpmind.ingestionorch.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.nageoffer.corpmind.data.entity.BaseEntity;

/**
 * 知识库表 {@code knowledge_bases} 映射：分块与检索相关策略由配置字段承载。
 * <p>继承 {@link BaseEntity}：主键、{@code domain_id}、审计时间由框架维护。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("knowledge_bases")
public class KnowledgeBaseEntity extends BaseEntity {

    /** 知识库唯一编码（业务键）。 */
    private String code;

    /** 展示名称。 */
    private String name;

    /** 描述文案。 */
    private String description;

    /** 可见性范围，如租户内公开/私有。 */
    private String visibility;

    /** 分块策略标识。 */
    @TableField("chunk_strategy")
    private String chunkStrategy;

    /** 分块目标长度。 */
    @TableField("chunk_size")
    private Integer chunkSize;

    /** 分块重叠长度。 */
    @TableField("chunk_overlap")
    private Integer chunkOverlap;

    /** 分块额外参数 JSON。 */
    @TableField("chunk_config")
    private String chunkConfig;

    /** 默认向量嵌入模型标识。 */
    @TableField("embedding_model")
    private String embeddingModel;

    /** 检索侧配置 JSON。 */
    @TableField("retrieval_config")
    private String retrievalConfig;

    /** 知识库生命周期状态，如 ACTIVE。 */
    private String status;
}

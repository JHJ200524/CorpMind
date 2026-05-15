package org.nageoffer.corpmind.chatbff.dal.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 知识库表 {@code knowledge_bases}。
 * <p>存储 RAG 检索域的元数据、默认分块与向量/检索配置；文档明细见 {@link DocumentMetaEntity}。
 */
@Data
@TableName("knowledge_bases")
@EqualsAndHashCode(callSuper = true)
public class KnowledgeBaseEntity extends BaseEntity {

    /** 租户内业务唯一编码，对应 API {@code KnowledgeBaseCreateRequest#code}。 */
    private String code;

    /** 展示名称。 */
    private String name;

    /** 可选描述，不参与向量检索。 */
    private String description;

    /** 可见性：如 PRIVATE、TENANT、PUBLIC（字符串枚举，由产品定义）。 */
    private String visibility;

    /** 默认分块策略标识，入库任务创建时作为默认值。 */
    private String chunkStrategy;

    /** 默认分块大小。 */
    private Integer chunkSize;

    /** 默认块重叠长度。 */
    private Integer chunkOverlap;

    /** 分块扩展参数 JSON（算法特有键值，避免频繁加列）。 */
    private String chunkConfig;

    /** 绑定的向量化模型名称或端点标识。 */
    private String embeddingModel;

    /** 检索参数 JSON：topK、score 阈值、混合检索权重等。 */
    private String retrievalConfig;

    /** 知识库状态，如 DRAFT、ACTIVE、DISABLED。 */
    private String status;
}

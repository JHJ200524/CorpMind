package org.nageoffer.corpmind.chatbff.dal.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 知识库表 {@code knowledge_bases} 映射。 */
@Data
@TableName("knowledge_bases")
@EqualsAndHashCode(callSuper = true)
public class KnowledgeBaseEntity extends BaseEntity {

    private String code;

    private String name;

    private String description;

    private String visibility;

    private String chunkStrategy;

    private Integer chunkSize;

    private Integer chunkOverlap;

    private String chunkConfig;

    private String embeddingModel;

    private String retrievalConfig;

    private String status;
}

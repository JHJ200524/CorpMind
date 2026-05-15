package org.nageoffer.corpmind.chatbff.model.response;

import lombok.Builder;
import lombok.Data;

/**
 * 知识库 API 返回体：元数据与默认分块策略摘要。
 */
@Data
@Builder
public class KnowledgeBaseResponse {

    /** 知识库主键。 */
    private Long id;

    /** 租户内业务编码。 */
    private String code;

    /** 展示名称。 */
    private String name;

    /** 描述（可选）。 */
    private String description;

    /** 默认分块策略标识。 */
    private String chunkStrategy;

    /** 默认分块大小。 */
    private Integer chunkSize;

    /** 默认块重叠长度。 */
    private Integer chunkOverlap;
}

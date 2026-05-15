package org.nageoffer.corpmind.chatbff.model.response;

import lombok.Builder;
import lombok.Data;

/** 知识库元数据响应。 */
@Data
@Builder
public class KnowledgeBaseResponse {

    private Long id;

    private String code;

    private String name;

    private String description;

    private String chunkStrategy;

    private Integer chunkSize;

    private Integer chunkOverlap;
}

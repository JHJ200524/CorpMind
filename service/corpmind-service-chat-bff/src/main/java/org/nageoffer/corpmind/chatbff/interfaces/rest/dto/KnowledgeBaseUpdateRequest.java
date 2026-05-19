package org.nageoffer.corpmind.chatbff.interfaces.rest.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/** 更新知识库请求体（字段均可选）。 */
@Data
public class KnowledgeBaseUpdateRequest {
    @Size(max = 128)
    private String name;
    private String description;
    private String visibility;
    private String status;
    private Integer chunkSize;
    private Integer chunkOverlap;
    private String embeddingModel;
}

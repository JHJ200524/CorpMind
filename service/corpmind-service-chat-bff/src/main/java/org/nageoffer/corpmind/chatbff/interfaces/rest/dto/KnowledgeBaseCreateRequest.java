package org.nageoffer.corpmind.chatbff.interfaces.rest.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 创建知识库请求体。 */
@Data
public class KnowledgeBaseCreateRequest {

    @NotBlank
    @Size(max = 64)
    private String code;
    @NotBlank
    @Size(max = 128)
    private String name;
    private String description;
    private String visibility = "PRIVATE";
    private String chunkStrategy = "DEFAULT";
    private Integer chunkSize = 512;
    private Integer chunkOverlap = 64;
    private String embeddingModel;
}

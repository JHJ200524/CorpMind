package org.nageoffer.corpmind.chatbff.model.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/** 创建知识库请求：编码、分块策略与分块参数等。 */
@Data
public class KnowledgeBaseCreateRequest {

    @NotBlank
    private String code;

    @NotBlank
    private String name;

    private String description;

    @NotBlank
    private String chunkStrategy;

    @Min(64)
    @Max(4096)
    private Integer chunkSize = 512;

    @Min(0)
    @Max(1024)
    private Integer chunkOverlap = 64;
}

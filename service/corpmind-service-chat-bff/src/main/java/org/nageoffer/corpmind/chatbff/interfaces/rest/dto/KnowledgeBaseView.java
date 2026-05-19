package org.nageoffer.corpmind.chatbff.interfaces.rest.dto;

import java.time.LocalDateTime;
import lombok.Builder;
import lombok.Data;

/** 知识库详情/列表视图。 */
@Data
@Builder
public class KnowledgeBaseView {
    private Long kbId;
    private String code;
    private String name;
    private String description;
    private String visibility;
    private String chunkStrategy;
    private Integer chunkSize;
    private Integer chunkOverlap;
    private String embeddingModel;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

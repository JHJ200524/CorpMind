package org.nageoffer.corpmind.chatbff.interfaces.rest.dto;

import java.time.LocalDateTime;
import lombok.Builder;
import lombok.Data;

/** 知识库文档列表项视图。 */
@Data
@Builder
public class DocumentView {
    private Long documentId;
    private Long kbId;
    private String sourceName;
    private String fileType;
    private Long fileSize;
    private String parseStatus;
    private String indexStatus;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

package org.nageoffer.corpmind.chatbff.interfaces.rest.dto;

import lombok.Builder;
import lombok.Data;

/** 文档预览元数据视图。 */
@Data
@Builder
public class DocumentPreviewView {
    private Long documentId;
    private String sourceName;
    private String objectKey;
    private String previewSummary;
    private String previewMeta;
}

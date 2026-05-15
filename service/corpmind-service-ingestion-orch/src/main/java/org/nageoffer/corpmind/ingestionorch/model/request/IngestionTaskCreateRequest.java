package org.nageoffer.corpmind.ingestionorch.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/** 创建入库任务请求体。 */
@Data
public class IngestionTaskCreateRequest {

    @NotNull
    private Long kbId;

    private Long documentId;

    @NotBlank
    private String sourceName;

    @NotBlank
    private String objectKey;

    @NotBlank
    private String documentType;
}

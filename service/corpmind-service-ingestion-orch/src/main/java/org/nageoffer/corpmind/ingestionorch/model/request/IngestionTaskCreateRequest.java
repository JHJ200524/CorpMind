package org.nageoffer.corpmind.ingestionorch.model.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * HTTP 创建入库任务的请求体。
 * <p>
 * 通常在客户端完成上传并取得 {@code objectKey} 后调用任务创建接口。
 * </p>
 */
@Data
public class IngestionTaskCreateRequest {

    /** 目标知识库 ID，必填。 */
    @NotNull
    private Long kbId;

    /** 已存在的文档行 ID；上传阶段未建文档时可空。 */
    private Long documentId;

    /** 源文件展示名，必填。 */
    @NotBlank
    private String sourceName;

    /** MinIO 对象键，必填。 */
    @NotBlank
    private String objectKey;

    /** 文档类型标识，必填。 */
    @NotBlank
    private String documentType;
}

package org.nageoffer.corpmind.ingestionorch.model.response;

import lombok.Builder;
import lombok.Data;

/**
 * 文件上传受理 API 的响应体。
 * <p>
 * 返回占位任务 ID、生成的 objectKey 与桶名，供后续 createTask 使用。
 * </p>
 */
@Data
@Builder
public class UploadAcceptedResponse {

    /** 与本次上传关联的占位任务 ID。 */
    private Long taskId;

    /** 客户端上传的原始文件名。 */
    private String fileName;

    /** 服务端生成的对象存储键。 */
    private String objectKey;

    /** 目标存储桶名称。 */
    private String bucket;

    /** 受理状态（如 UPLOADED_PENDING_TASK）。 */
    private String status;
}

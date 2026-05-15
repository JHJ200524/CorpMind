package org.nageoffer.corpmind.ingestionorch.model.response;

import lombok.Builder;
import lombok.Data;

/** 文件上传受理结果：任务 ID、对象键与桶名等。 */
@Data
@Builder
public class UploadAcceptedResponse {

    private Long taskId;

    private String fileName;

    private String objectKey;

    private String bucket;

    private String status;
}

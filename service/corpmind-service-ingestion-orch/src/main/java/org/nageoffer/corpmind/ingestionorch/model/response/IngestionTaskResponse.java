package org.nageoffer.corpmind.ingestionorch.model.response;

import lombok.Builder;
import lombok.Data;

/**
 * 入库任务创建或查询接口的响应体。
 */
@Data
@Builder
public class IngestionTaskResponse {

    /** 任务主键。 */
    private Long taskId;

    /** 当前状态码（如 PENDING、RUNNING）。 */
    private String status;

    /** 进度 0–100。 */
    private Integer progress;

    /** 人类可读说明或错误摘要。 */
    private String message;
}

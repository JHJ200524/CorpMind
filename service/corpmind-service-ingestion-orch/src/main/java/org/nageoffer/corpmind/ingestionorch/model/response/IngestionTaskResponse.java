package org.nageoffer.corpmind.ingestionorch.model.response;

import lombok.Builder;
import lombok.Data;

/** 入库任务状态查询/创建返回。 */
@Data
@Builder
public class IngestionTaskResponse {

    private Long taskId;

    private String status;

    private Integer progress;

    private String message;
}

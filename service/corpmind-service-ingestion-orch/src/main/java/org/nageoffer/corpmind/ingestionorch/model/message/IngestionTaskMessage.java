package org.nageoffer.corpmind.ingestionorch.model.message;

import lombok.Builder;
import lombok.Data;

/** 投递至 Redis Stream / MQ 的入库任务载荷。 */
@Data
@Builder
public class IngestionTaskMessage {

    private Long taskId;

    private Long kbId;

    private Long documentId;

    private String objectKey;

    private String sourceName;

    private String documentType;
}

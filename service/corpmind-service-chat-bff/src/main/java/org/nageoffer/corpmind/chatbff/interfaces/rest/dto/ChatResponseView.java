package org.nageoffer.corpmind.chatbff.interfaces.rest.dto;

import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Data;

/** 同步对话补全响应视图。 */
@Data
@Builder
public class ChatResponseView {
    private Long sessionId;
    private Long turnId;
    private String answer;
    private List<CitationView> citations;
    private Map<String, Object> tokenUsage;
    private String traceId;
    private String status;
    private Integer latencyMs;
    private String model;
    private String finishReason;
}

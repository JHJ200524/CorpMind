package org.nageoffer.corpmind.chatbff.interfaces.rest.dto;

import java.util.Map;
import lombok.Builder;
import lombok.Data;

/** 推送给前端的 SSE 业务事件（与 Agent-Runtime 事件类型对齐）。 */
@Data
@Builder
public class SseEventView {

    /** 事件类型：start / token / citation / done / error 等。 */
    private String type;
    private String traceId;
    private Long sessionId;
    private Long turnId;
    private Long sequence;
    /** 事件载荷，结构随 type 变化。 */
    private Map<String, Object> data;
}

package org.nageoffer.corpmind.chatbff.model.response;

import lombok.Builder;
import lombok.Data;

/** SSE 中单条流式事件：类型、内容与追踪 ID。 */
@Data
@Builder
public class ChatStreamEvent {

    private String type;

    private String content;

    private String traceId;
}

package org.nageoffer.corpmind.chatbff.model.response;

import lombok.Builder;
import lombok.Data;

/**
 * SSE 流中单条事件的载荷，序列化后作为 {@code data:} 字段下发给浏览器。
 * <p>{@code type} 与 {@link org.springframework.http.codec.ServerSentEvent#event()} 对齐。
 * </p>
 */
@Data
@Builder
public class ChatStreamEvent {

    /** 事件类型：如 ack、message、done、error。 */
    private String type;

    /** 文本片段或状态说明；token 流式时多次 message 累加为用户可见回复。 */
    private String content;

    /** 本轮对话追踪 ID，写入 SSE {@code id:} 与审计/日志关联。 */
    private String traceId;
}

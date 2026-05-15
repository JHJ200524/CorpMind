package org.nageoffer.corpmind.chatbff.client.impl;

import java.util.UUID;
import org.nageoffer.corpmind.chatbff.client.AgentRuntimeClient;
import org.nageoffer.corpmind.chatbff.model.request.ChatStreamRequest;
import org.nageoffer.corpmind.chatbff.model.response.ChatStreamEvent;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

/**
 * 本地开发用 {@link AgentRuntimeClient}：返回固定 ack / message / done 三段 SSE 事件。
 * <p>不发起真实 HTTP；联调前端 SSE 解析与 ChatController 映射逻辑。
 * </p>
 */
@Component
public class StubAgentRuntimeClient implements AgentRuntimeClient {

    /** {@inheritDoc} */
    @Override
    public Flux<ChatStreamEvent> streamChat(ChatStreamRequest request) {
        // sessionId 暂未参与 Stub 逻辑；真实实现需带上会话上下文调用 Agent
        String traceId = UUID.randomUUID().toString();
        // 取出用户本轮输入，用于桩回复文案
        String userMessage = request.getMessage();

        // 第一段：受理确认
        ChatStreamEvent ack = ChatStreamEvent.builder()
                .type("ack")
                .content("Chat-BFF accepted the request and will delegate to Agent-Runtime later.")
                .traceId(traceId)
                .build();

        // 第二段：模拟助手正文
        ChatStreamEvent message = ChatStreamEvent.builder()
                .type("message")
                .content("Stub response for: " + userMessage)
                .traceId(traceId)
                .build();

        // 第三段：流结束标记
        ChatStreamEvent done = ChatStreamEvent.builder()
                .type("done")
                .content("stream-complete")
                .traceId(traceId)
                .build();

        // Flux.just 顺序发射且热完成；与真实 token 流相比无 delay/backpressure 模拟
        return Flux.just(ack, message, done);
    }
}

package org.nageoffer.corpmind.chatbff.client.impl;

import java.util.UUID;
import org.nageoffer.corpmind.chatbff.client.AgentRuntimeClient;
import org.nageoffer.corpmind.chatbff.model.request.ChatStreamRequest;
import org.nageoffer.corpmind.chatbff.model.response.ChatStreamEvent;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

/** 本地开发用 {@link AgentRuntimeClient}：返回固定 ack / message / done 三段 SSE 事件。 */
@Component
public class StubAgentRuntimeClient implements AgentRuntimeClient {

    @Override
    public Flux<ChatStreamEvent> streamChat(ChatStreamRequest request) {
        String traceId = UUID.randomUUID().toString();
        return Flux.just(
                ChatStreamEvent.builder()
                        .type("ack")
                        .content("Chat-BFF accepted the request and will delegate to Agent-Runtime later.")
                        .traceId(traceId)
                        .build(),
                ChatStreamEvent.builder()
                        .type("message")
                        .content("Stub response for: " + request.getMessage())
                        .traceId(traceId)
                        .build(),
                ChatStreamEvent.builder()
                        .type("done")
                        .content("stream-complete")
                        .traceId(traceId)
                        .build()
        );
    }
}

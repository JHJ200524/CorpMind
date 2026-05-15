package org.nageoffer.corpmind.chatbff.client;

import org.nageoffer.corpmind.chatbff.model.request.ChatStreamRequest;
import org.nageoffer.corpmind.chatbff.model.response.ChatStreamEvent;
import reactor.core.publisher.Flux;

/** 调用 Python Agent-Runtime 的对话流式 HTTP/gRPC 客户端抽象。 */
public interface AgentRuntimeClient {

    Flux<ChatStreamEvent> streamChat(ChatStreamRequest request);
}

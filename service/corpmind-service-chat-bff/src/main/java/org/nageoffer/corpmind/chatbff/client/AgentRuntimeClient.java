package org.nageoffer.corpmind.chatbff.client;

import org.nageoffer.corpmind.chatbff.model.request.ChatStreamRequest;
import org.nageoffer.corpmind.chatbff.model.response.ChatStreamEvent;
import reactor.core.publisher.Flux;

/**
 * 调用 Python Agent-Runtime 的对话流式 HTTP/gRPC 客户端抽象。
 * <p>生产实现使用 {@link org.springframework.web.reactive.function.client.WebClient} 或 gRPC stub；
 * 本地默认 {@link org.nageoffer.corpmind.chatbff.client.impl.StubAgentRuntimeClient}。
 * </p>
 */
public interface AgentRuntimeClient {

    /**
     * 向 Agent 发起一轮流式对话，按事件推送 token 与元数据。
     *
     * @param request 会话 ID 与用户消息
     * @return 冷/热 {@link Flux}，元素为 SSE 领域事件
     */
    Flux<ChatStreamEvent> streamChat(ChatStreamRequest request);
}

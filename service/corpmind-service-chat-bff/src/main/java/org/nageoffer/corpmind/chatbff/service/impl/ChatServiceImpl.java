package org.nageoffer.corpmind.chatbff.service.impl;

import org.nageoffer.corpmind.chatbff.client.AgentRuntimeClient;
import org.nageoffer.corpmind.chatbff.model.request.ChatStreamRequest;
import org.nageoffer.corpmind.chatbff.model.response.ChatStreamEvent;
import org.nageoffer.corpmind.chatbff.service.ChatService;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

/**
 * {@link ChatService} 默认实现：透传调用 {@link AgentRuntimeClient#streamChat}。
 */
@Service
public class ChatServiceImpl implements ChatService {

    private final AgentRuntimeClient agentRuntimeClient;

    /**
     * @param agentRuntimeClient Agent-Runtime HTTP/流式客户端
     */
    public ChatServiceImpl(AgentRuntimeClient agentRuntimeClient) {
        // 运行时唯一实现由 @Component 决定：StubAgentRuntimeClient 或未来的 WebClient 实现
        this.agentRuntimeClient = agentRuntimeClient;
    }

    /** {@inheritDoc} */
    @Override
    public Flux<ChatStreamEvent> stream(ChatStreamRequest request) {
        // request 已在 Controller 经 @Valid 校验 sessionId、message
        // 不在此层做 RAG/会话持久化；事件顺序与背压策略完全交给 AgentRuntimeClient
        return agentRuntimeClient.streamChat(request);
    }
}

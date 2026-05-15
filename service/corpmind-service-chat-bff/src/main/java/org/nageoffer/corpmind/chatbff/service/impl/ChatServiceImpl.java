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

    public ChatServiceImpl(AgentRuntimeClient agentRuntimeClient) {
        this.agentRuntimeClient = agentRuntimeClient;
    }

    @Override
    public Flux<ChatStreamEvent> stream(ChatStreamRequest request) {
        return agentRuntimeClient.streamChat(request);
    }
}

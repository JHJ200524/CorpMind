package org.nageoffer.corpmind.chatbff.service;

import org.nageoffer.corpmind.chatbff.model.request.ChatStreamRequest;
import org.nageoffer.corpmind.chatbff.model.response.ChatStreamEvent;
import reactor.core.publisher.Flux;

/**
 * 对话流领域服务：将用户消息委托给 Agent-Runtime，返回流式事件序列。
 * <p>由 {@link org.nageoffer.corpmind.chatbff.service.impl.ChatServiceImpl} 实现，
 * {@link org.nageoffer.corpmind.chatbff.controller.ChatController} 负责 SSE 封装。
 * </p>
 */
public interface ChatService {

    /**
     * 建立与下游的对话流，按事件推送 token/元数据等。
     *
     * @param request 流式对话请求（会话、消息内容等）
     * @return 冷/热流由实现决定的事件序列
     */
    Flux<ChatStreamEvent> stream(ChatStreamRequest request);
}

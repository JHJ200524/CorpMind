package org.nageoffer.corpmind.chatbff.service;

import org.nageoffer.corpmind.chatbff.model.request.ChatStreamRequest;
import org.nageoffer.corpmind.chatbff.model.response.ChatStreamEvent;
import reactor.core.publisher.Flux;

/** 对话流业务：将用户消息委托给 Agent-Runtime，返回流式事件序列。 */
public interface ChatService {

    Flux<ChatStreamEvent> stream(ChatStreamRequest request);
}

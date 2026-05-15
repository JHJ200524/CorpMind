package org.nageoffer.corpmind.chatbff.controller;

import jakarta.validation.Valid;
import org.nageoffer.corpmind.chatbff.model.request.ChatStreamRequest;
import org.nageoffer.corpmind.chatbff.model.response.ChatStreamEvent;
import org.nageoffer.corpmind.chatbff.service.ChatService;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

/**
 * 对话流式 HTTP 入口。
 * <p>路径前缀 {@code /api/chat}；鉴权与用户头由网关注入，本层不重复校验 JWT。
 * <p>响应为 SSE（{@code text/event-stream}），非 {@link org.nageoffer.corpmind.convention.result.Result} 包装。
 */
@RestController
@RequestMapping("/api/chat")
public class ChatController {

    /** 编排 Agent-Runtime 流式对话。 */
    private final ChatService chatService;

    /**
     * @param chatService 委托 Agent-Runtime 产生 {@link ChatStreamEvent} 流
     */
    public ChatController(ChatService chatService) {
        // 构造器注入，便于测试替换 Mock ChatService
        this.chatService = chatService;
    }

    /**
     * 发起一轮流式对话。
     *
     * <ul>
     *   <li>请求：{@link ChatStreamRequest}，{@code sessionId} + {@code message} 必填</li>
     *   <li>响应：{@link ServerSentEvent} 序列，{@code event} 为 ack/message/done 等</li>
     *   <li>持久化：完整问答写入 {@code conversations} 表由 Service/Agent 侧完成（当前桩未写库）</li>
     * </ul>
     */
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<ChatStreamEvent>> stream(@Valid @RequestBody ChatStreamRequest request) {
        // 从 Service 取得领域事件流
        return chatService.stream(request)
                // 将 ChatStreamEvent 映射为 Spring SSE 帧（event / id / data）
                .map(event -> ServerSentEvent.<ChatStreamEvent>builder()
                        .event(event.getType())
                        .id(event.getTraceId())
                        .data(event)
                        .build());
    }
}

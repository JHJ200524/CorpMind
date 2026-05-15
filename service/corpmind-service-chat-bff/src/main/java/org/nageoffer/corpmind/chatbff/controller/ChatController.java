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
 * 对话流式接口：以 SSE 将 {@link ChatStreamEvent} 推送给前端。
 */
@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<ChatStreamEvent>> stream(@Valid @RequestBody ChatStreamRequest request) {
        return chatService.stream(request)
                .map(event -> ServerSentEvent.<ChatStreamEvent>builder()
                        .event(event.getType())
                        .id(event.getTraceId())
                        .data(event)
                        .build());
    }
}

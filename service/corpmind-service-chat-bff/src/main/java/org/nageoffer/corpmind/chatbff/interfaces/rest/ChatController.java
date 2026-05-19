package org.nageoffer.corpmind.chatbff.interfaces.rest;

import jakarta.validation.Valid;
import org.nageoffer.corpmind.chatbff.application.service.ChatApplicationService;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.ChatRequestPayload;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.ChatResponseView;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.SseEventView;
import org.nageoffer.corpmind.convention.result.Result;
import org.nageoffer.corpmind.web.Results;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * 对话 REST 适配层：SSE 流式与同步补全。
 * <p>路径前缀 {@code /api/v1/chat}，由网关透传用户/域头后访问。</p>
 */
@RestController
@RequestMapping("/api/v1/chat")
public class ChatController {

    private final ChatApplicationService chatApplicationService;

    public ChatController(ChatApplicationService chatApplicationService) {
        this.chatApplicationService = chatApplicationService;
    }

    /**
     * <p><b>方法职责：</b>将应用层 SSE 事件封装为 {@link ServerSentEvent} 推送给前端。</p>
     * <p><b>执行链路：</b>{@link ChatApplicationService#stream} → 映射 event/id/data → WebFlux 写出。</p>
     * <p><b>异常兜底：</b>应用层已发射 error 类型事件；未捕获异常由全局异常处理器处理。</p>
     * <p><b>返回含义：</b>无限流 {@code Flux}，客户端按 event 类型消费 token/citation/done。</p>
     */
    @PostMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<SseEventView>> stream(@Valid @RequestBody ChatRequestPayload request) {
        return chatApplicationService.stream(request)
                .map(event -> ServerSentEvent.<SseEventView>builder()
                        .event(event.getType())
                        .id(event.getTraceId())
                        .data(event)
                        .build());
    }

    /**
     * <p><b>方法职责：</b>同步一次对话补全并包装统一 {@link Result}。</p>
     * <p><b>执行链路：</b>{@link ChatApplicationService#complete} → {@link Results#success}。</p>
     * <p><b>异常兜底：</b>Agent/持久化失败由全局异常处理；turn 状态在应用层标 FAILED。</p>
     * <p><b>返回含义：</b>含 {@link ChatResponseView} 的成功 Result。</p>
     */
    @PostMapping(value = "/completions")
    public Mono<Result<ChatResponseView>> complete(@Valid @RequestBody ChatRequestPayload request) {
        return chatApplicationService.complete(request).map(Results::success);
    }
}

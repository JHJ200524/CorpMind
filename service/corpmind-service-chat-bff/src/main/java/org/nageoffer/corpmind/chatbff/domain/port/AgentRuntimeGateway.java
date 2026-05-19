package org.nageoffer.corpmind.chatbff.domain.port;

import org.nageoffer.corpmind.chatbff.domain.model.ChatRuntimeCommand;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.ChatResponseView;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.SseEventView;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Agent-Runtime 防腐端口：BFF 不感知 gRPC/HTTP 细节。
 */
public interface AgentRuntimeGateway {

    /**
     * <p><b>方法职责：</b>发起流式对话并返回统一 SSE 视图事件流。</p>
     * <p><b>执行链路：</b>由 {@link org.nageoffer.corpmind.chatbff.infrastructure.grpc.GrpcAgentRuntimeGateway} 调用 {@code StreamChat}。</p>
     * <p><b>异常兜底：</b>以 Reactor error 信号向上传递。</p>
     * <p><b>返回含义：</b>{@code Flux<SseEventView>}，直至 done 或 error。</p>
     */
    Flux<SseEventView> stream(ChatRuntimeCommand command);

    /**
     * <p><b>方法职责：</b>一次性完成对话并返回完整回答。</p>
     * <p><b>执行链路：</b>调用 {@code CompleteChat} RPC。</p>
     * <p><b>异常兜底：</b>{@code Mono.error}。</p>
     * <p><b>返回含义：</b>{@link ChatResponseView}。</p>
     */
    Mono<ChatResponseView> complete(ChatRuntimeCommand command);
}

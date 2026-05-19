package org.nageoffer.corpmind.chatbff.infrastructure.grpc;

import com.google.protobuf.Int64Value;
import com.google.protobuf.Struct;
import io.grpc.ManagedChannel;
import io.grpc.stub.StreamObserver;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.nageoffer.corpmind.chatbff.config.ChatBffProperties;
import org.nageoffer.corpmind.chatbff.domain.model.ChatRuntimeCommand;
import org.nageoffer.corpmind.chatbff.domain.port.AgentRuntimeGateway;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.ChatResponseView;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.CitationView;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.SseEventView;
import org.nageoffer.corpmind.proto.rag.v1.AgentRuntimeServiceGrpc;
import org.nageoffer.corpmind.proto.rag.v1.AuthContext;
import org.nageoffer.corpmind.proto.rag.v1.ChatStreamEvent;
import org.nageoffer.corpmind.proto.rag.v1.Citation;
import org.nageoffer.corpmind.proto.rag.v1.RequestContext;
import org.nageoffer.corpmind.proto.rag.v1.TraceContext;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * {@link AgentRuntimeGateway} 的 gRPC 适配：双向流式 {@code StreamChat} 与阻塞 {@code CompleteChat}。
 */
@Component
public class GrpcAgentRuntimeGateway implements AgentRuntimeGateway {

    private final AgentRuntimeServiceGrpc.AgentRuntimeServiceStub asyncStub;
    private final AgentRuntimeServiceGrpc.AgentRuntimeServiceBlockingStub blockingStub;
    private final ChatBffProperties properties;

    public GrpcAgentRuntimeGateway(ManagedChannel agentRuntimeManagedChannel, ChatBffProperties properties) {
        this.asyncStub = AgentRuntimeServiceGrpc.newStub(agentRuntimeManagedChannel);
        this.blockingStub = AgentRuntimeServiceGrpc.newBlockingStub(agentRuntimeManagedChannel);
        this.properties = properties;
    }

    /**
     * <p><b>方法职责：</b>将领域命令转为 Protobuf 并订阅 Agent-Runtime 服务端流。</p>
     * <p><b>执行链路：</b>{@link #toProto} → asyncStub {@code streamChat} → {@link #toSse} 映射每个 {@link ChatStreamEvent}。</p>
     * <p><b>异常兜底：</b>gRPC {@code onError} 写入 Reactor sink.error。</p>
     * <p><b>返回含义：</b>与前端约定一致的 SSE 视图流。</p>
     */
    @Override
    public Flux<SseEventView> stream(ChatRuntimeCommand command) {
        org.nageoffer.corpmind.proto.rag.v1.ChatRequest request = toProto(command);
        long deadlineMs = properties.getAgentRuntime().getGrpc().getDeadlineMs();
        return Flux.create(sink -> asyncStub.withDeadlineAfter(deadlineMs, TimeUnit.MILLISECONDS)
                .streamChat(request, new StreamObserver<>() {
                    @Override
                    public void onNext(ChatStreamEvent event) {
                        sink.next(toSse(event));
                    }

                    @Override
                    public void onError(Throwable throwable) {
                        sink.error(throwable);
                    }

                    @Override
                    public void onCompleted() {
                        sink.complete();
                    }
                }));
    }

    /**
     * <p><b>方法职责：</b>阻塞调用 CompleteChat 并映射为 REST 响应视图。</p>
     * <p><b>执行链路：</b>{@link #toProto} → blockingStub + deadline → {@link #toResponse}。</p>
     * <p><b>异常兜底：</b>异常在 boundedElastic 上抛出，由 {@link } 标记 FAILED。</p>
     * <p><b>返回含义：</b>完整 {@link ChatResponseView}。</p>
     */
    @Override
    public Mono<ChatResponseView> complete(ChatRuntimeCommand command) {
        org.nageoffer.corpmind.proto.rag.v1.ChatRequest request = toProto(command);
        long deadlineMs = properties.getAgentRuntime().getGrpc().getDeadlineMs();
        return Mono.fromCallable(() -> blockingStub.withDeadlineAfter(deadlineMs, TimeUnit.MILLISECONDS).completeChat(request))
                .map(this::toResponse)
                .subscribeOn(Schedulers.boundedElastic());
    }

    private org.nageoffer.corpmind.proto.rag.v1.ChatRequest toProto(ChatRuntimeCommand command) {
        org.nageoffer.corpmind.proto.rag.v1.ChatRequest.Builder builder =
                org.nageoffer.corpmind.proto.rag.v1.ChatRequest.newBuilder()
                        .setContext(RequestContext.newBuilder()
                                .setSourceService("corpmind-service-chat-bff")
                                .setTrace(TraceContext.newBuilder().setTraceId(nullToEmpty(command.getTraceId())).build())
                                .setAuth(AuthContext.newBuilder()
                                        .setDomainId(String.valueOf(command.getDomainId()))
                                        .setUserId(String.valueOf(command.getUserId()))
                                        .addAllRoles(command.getRoles() == null ? List.of() : command.getRoles())
                                        .build())
                                .build())
                        .setQuery(command.getQuery())
                        .setKbId(command.getKbId())
                        .setStream(command.isStream())
                        .setTopK(command.getTopK())
                        .setRetrievalThreshold(command.getRetrievalThreshold())
                        .setEnableRewrite(command.isEnableRewrite())
                        .setEnableRerank(command.isEnableRerank())
                        .setEnableAgent(command.isEnableAgent())
                        .setMetadata(Struct.newBuilder().build());
        if (command.getSessionId() != null) {
            builder.setSessionId(Int64Value.of(command.getSessionId()));
        }
        if (command.getTurnId() != null) {
            builder.setTurnId(Int64Value.of(command.getTurnId()));
        }
        return builder.build();
    }

    private SseEventView toSse(ChatStreamEvent event) {
        return switch (event.getPayloadCase()) {
            case STARTED -> base(event, "start", Map.of("message", event.getStarted().getMessage()));
            case TOKEN -> base(event, "token", Map.of("text", event.getToken().getText(), "index", event.getToken().getIndex()));
            case CITATION -> base(event, "citation", Map.of("citation", toCitation(event.getCitation().getCitation())));
            case TOOL_CALL -> base(event, "tool_call", Map.of(
                    "toolCallId", event.getToolCall().getToolCallId(),
                    "toolName", event.getToolCall().getToolName(),
                    "argumentsJson", event.getToolCall().getArgumentsJson()));
            case TOOL_RESULT -> base(event, "tool_result", Map.of(
                    "toolCallId", event.getToolResult().getToolCallId(),
                    "toolName", event.getToolResult().getToolName(),
                    "resultJson", event.getToolResult().getResultJson(),
                    "success", event.getToolResult().getSuccess()));
            case DONE -> base(event, "done", Map.of("response", toResponse(event.getDone().getResponse())));
            case ERROR -> base(event, "error", Map.of(
                    "code", event.getError().getCode(),
                    "message", event.getError().getMessage(),
                    "retryable", event.getError().getRetryable()));
            case PAYLOAD_NOT_SET -> base(event, "error", Map.of("code", "EMPTY_EVENT", "message", "Agent-Runtime returned empty event"));
        };
    }

    private SseEventView base(ChatStreamEvent event, String type, Map<String, Object> data) {
        return SseEventView.builder()
                .type(type)
                .traceId(event.getTraceId())
                .sessionId(event.hasSessionId() ? event.getSessionId().getValue() : null)
                .turnId(event.hasTurnId() ? event.getTurnId().getValue() : null)
                .sequence(event.getSequence())
                .data(data)
                .build();
    }

    private ChatResponseView toResponse(org.nageoffer.corpmind.proto.rag.v1.ChatResponse response) {
        return ChatResponseView.builder()
                .sessionId(response.hasSessionId() ? response.getSessionId().getValue() : null)
                .turnId(response.hasTurnId() ? response.getTurnId().getValue() : null)
                .answer(response.getAnswer())
                .citations(response.getCitationsList().stream().map(this::toCitation).toList())
                .tokenUsage(Map.of("input", response.getTokenCount().getInput(), "output", response.getTokenCount().getOutput()))
                .latencyMs(response.getLatencyMs())
                .model(response.getModel())
                .finishReason(response.getFinishReason())
                .traceId(response.getTraceId())
                .status("COMPLETED")
                .build();
    }

    private CitationView toCitation(Citation citation) {
        return CitationView.builder()
                .docId(citation.getDocId())
                .docName(citation.getDocName())
                .chunkIndex(citation.getChunkIndex())
                .text(citation.getText())
                .score(citation.getScore())
                .pageNumber(citation.getPageNumber())
                .build();
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}

package org.nageoffer.corpmind.chatbff.application.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.nageoffer.corpmind.chatbff.domain.port.AgentRuntimeGateway;
import org.nageoffer.corpmind.chatbff.infrastructure.persistence.entity.ConversationEntity;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.ChatRequestPayload;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.ChatResponseView;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.SseEventView;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
public class ChatApplicationService {

    private final AgentRuntimeGateway agentRuntimeGateway;
    private final ChatTurnPersistenceService chatTurnPersistenceService;

    public ChatApplicationService(AgentRuntimeGateway agentRuntimeGateway,
                                  ChatTurnPersistenceService chatTurnPersistenceService) {
        this.agentRuntimeGateway = agentRuntimeGateway;
        this.chatTurnPersistenceService = chatTurnPersistenceService;
    }

    public Flux<SseEventView> stream(ChatRequestPayload payload) {
        ChatTurnPersistenceService.PreparedTurn prepared = chatTurnPersistenceService.prepareTurn(payload, true);
        StringBuilder answer = new StringBuilder();
        List<Object> citations = new ArrayList<>();
        AtomicBoolean terminal = new AtomicBoolean(false);
        AtomicReference<ChatResponseView> finalResponse = new AtomicReference<>();

        SseEventView start = SseEventView.builder()
                .type("start")
                .traceId(prepared.command().getTraceId())
                .sessionId(prepared.session().getId())
                .turnId(prepared.turn().getId())
                .sequence(0L)
                .data(Map.of("message", "accepted"))
                .build();

        return Flux.concat(Flux.just(start), agentRuntimeGateway.stream(prepared.command()))
                .doOnNext(event -> handleStreamEvent(prepared.turn(), event, answer, citations, finalResponse, terminal))
                .doOnError(error -> chatTurnPersistenceService.markFailed(
                        prepared.turn().getId(),
                        prepared.command().getTraceId(),
                        error.getMessage()))
                .onErrorResume(error -> Flux.just(SseEventView.builder()
                        .type("error")
                        .traceId(prepared.command().getTraceId())
                        .sessionId(prepared.session().getId())
                        .turnId(prepared.turn().getId())
                        .data(Map.of(
                                "code", "AGENT_RUNTIME_ERROR",
                                "message", error.getMessage() == null ? "Agent-Runtime error" : error.getMessage()))
                        .build()))
                .doFinally(signal -> {
                    if (!terminal.get() && signal.name().equals("CANCEL")) {
                        chatTurnPersistenceService.markCancelled(
                                prepared.turn().getId(),
                                prepared.command().getTraceId(),
                                answer.toString(),
                                citations);
                    }
                });
    }

    public Mono<ChatResponseView> complete(ChatRequestPayload payload) {
        ChatTurnPersistenceService.PreparedTurn prepared = chatTurnPersistenceService.prepareTurn(payload, false);
        return agentRuntimeGateway.complete(prepared.command())
                .doOnNext(response -> chatTurnPersistenceService.markCompleted(prepared.turn().getId(), response))
                .doOnError(error -> chatTurnPersistenceService.markFailed(
                        prepared.turn().getId(),
                        prepared.command().getTraceId(),
                        error.getMessage()));
    }

    private void handleStreamEvent(ConversationEntity turn,
                                   SseEventView event,
                                   StringBuilder answer,
                                   List<Object> citations,
                                   AtomicReference<ChatResponseView> finalResponse,
                                   AtomicBoolean terminal) {
        if ("token".equals(event.getType())) {
            Object token = event.getData().get("text");
            if (token != null) {
                answer.append(token);
            }
            return;
        }

        if ("citation".equals(event.getType())) {
            citations.add(event.getData().get("citation"));
            return;
        }

        if ("done".equals(event.getType())) {
            Object response = event.getData().get("response");
            if (response instanceof ChatResponseView chatResponse) {
                finalResponse.set(chatResponse);
                chatTurnPersistenceService.markCompleted(turn.getId(), chatResponse);
            } else {
                chatTurnPersistenceService.markCompleted(turn.getId(), turn.getTraceId(), answer.toString(), citations);
            }
            terminal.set(true);
            return;
        }

        if ("error".equals(event.getType())) {
            chatTurnPersistenceService.markFailed(
                    turn.getId(),
                    turn.getTraceId(),
                    String.valueOf(event.getData().get("message")));
            terminal.set(true);
        }
    }
}

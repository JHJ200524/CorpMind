package org.nageoffer.corpmind.chatbff.infrastructure.grpc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.google.protobuf.Int64Value;
import io.grpc.ManagedChannel;
import org.junit.jupiter.api.Test;
import org.nageoffer.corpmind.chatbff.config.ChatBffProperties;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.SseEventView;
import org.nageoffer.corpmind.proto.rag.v1.ChatStreamEvent;
import org.nageoffer.corpmind.proto.rag.v1.StreamStarted;
import org.springframework.test.util.ReflectionTestUtils;

class GrpcAgentRuntimeGatewayTest {

    @Test
    void shouldMapStartedProtoEventToSseStartEvent() {
        GrpcAgentRuntimeGateway gateway =
                new GrpcAgentRuntimeGateway(mock(ManagedChannel.class), new ChatBffProperties());
        ChatStreamEvent event = ChatStreamEvent.newBuilder()
                .setTraceId("trace-1")
                .setSessionId(Int64Value.of(11L))
                .setTurnId(Int64Value.of(22L))
                .setSequence(1L)
                .setStarted(StreamStarted.newBuilder().setMessage("stream started").build())
                .build();

        SseEventView sse = ReflectionTestUtils.invokeMethod(gateway, "toSse", event);

        assertThat(sse).isNotNull();
        assertThat(sse.getType()).isEqualTo("start");
        assertThat(sse.getTraceId()).isEqualTo("trace-1");
        assertThat(sse.getSessionId()).isEqualTo(11L);
        assertThat(sse.getTurnId()).isEqualTo(22L);
        assertThat(sse.getSequence()).isEqualTo(1L);
        assertThat(sse.getData()).containsEntry("message", "stream started");
    }
}

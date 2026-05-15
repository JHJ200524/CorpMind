package org.nageoffer.corpmind.chatbff.client.impl;

import lombok.extern.slf4j.Slf4j;
import org.nageoffer.corpmind.chatbff.client.IngestionOrchClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/** 本地开发用 {@link IngestionOrchClient}：仅打日志，不发起真实 HTTP。 */
@Slf4j
@Component
public class StubIngestionOrchClient implements IngestionOrchClient {

    @Override
    public Mono<Void> notifyKnowledgeBaseUpdated(Long knowledgeBaseId) {
        if (knowledgeBaseId == null) {
            // 与真实 HTTP 客户端对齐：非法 ID 直接完成空 Mono，避免 NPE
            return Mono.empty();
        }
        // 预期契约示例：POST /internal/kbs/{id}/refresh 或消息队列事件
        log.debug("Knowledge base {} changed. Hook Ingestion-Orch callback here.", knowledgeBaseId);
        return Mono.empty();
    }
}

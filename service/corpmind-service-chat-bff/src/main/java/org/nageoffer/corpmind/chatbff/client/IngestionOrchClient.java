package org.nageoffer.corpmind.chatbff.client;

import reactor.core.publisher.Mono;

/** 调用 Ingestion-Orch 的轻量回调（如知识库元数据变更通知）。 */
public interface IngestionOrchClient {

    Mono<Void> notifyKnowledgeBaseUpdated(Long knowledgeBaseId);
}

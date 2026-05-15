package org.nageoffer.corpmind.chatbff.client;

import reactor.core.publisher.Mono;

/**
 * 调用 Ingestion-Orch 的轻量回调客户端。
 * <p>用于知识库元数据变更后触发索引刷新或编排任务，不阻塞 BFF 主线程。
 * </p>
 */
public interface IngestionOrchClient {

    /**
     * 通知入库编排服务：指定知识库配置或文档集合已变更。
     *
     * @param knowledgeBaseId 知识库主键；null 时实现应返回 {@link Mono#empty()}
     * @return 完成信号，无业务 payload
     */
    Mono<Void> notifyKnowledgeBaseUpdated(Long knowledgeBaseId);
}

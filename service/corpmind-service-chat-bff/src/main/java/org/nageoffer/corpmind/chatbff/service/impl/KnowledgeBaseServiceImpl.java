package org.nageoffer.corpmind.chatbff.service.impl;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.nageoffer.corpmind.chatbff.client.IngestionOrchClient;
import org.nageoffer.corpmind.chatbff.model.request.KnowledgeBaseCreateRequest;
import org.nageoffer.corpmind.chatbff.model.response.KnowledgeBaseResponse;
import org.nageoffer.corpmind.chatbff.service.KnowledgeBaseService;
import org.nageoffer.corpmind.user.config.DomainContextInitializer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@link KnowledgeBaseService} 桩实现：应用域上下文、分配本地 ID，并在创建后异步通知入库编排。
 */
@Service
public class KnowledgeBaseServiceImpl implements KnowledgeBaseService {

    /** 与 Session/Feedback 桩相同：仅用于联调展示，非 DB 序列。 */
    private static final AtomicLong ID_SEQUENCE = new AtomicLong(1L);

    /** 知识库变更后通知 Ingestion-Orch。 */
    private final IngestionOrchClient ingestionOrchClient;

    /** 多租户域上下文。 */
    private final DomainContextInitializer domainContextInitializer;

    /**
     * @param ingestionOrchClient      入库编排通知客户端
     * @param domainContextInitializer 多租户域上下文
     */
    public KnowledgeBaseServiceImpl(IngestionOrchClient ingestionOrchClient,
                                    DomainContextInitializer domainContextInitializer) {
        // 保存下游客户端引用
        this.ingestionOrchClient = ingestionOrchClient;
        // 保存域初始化器，list/create 前 apply
        this.domainContextInitializer = domainContextInitializer;
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(readOnly = true)
    public List<KnowledgeBaseResponse> list() {
        // 写入当前请求的 tenant/user 域
        domainContextInitializer.applyCurrentDomain();
        // chunk 参数等列表项摘要待 KnowledgeBaseMapper 接入后填充
        return List.of();
    }

    /** {@inheritDoc} */
    @Override
    @Transactional
    public KnowledgeBaseResponse create(KnowledgeBaseCreateRequest request) {
        // 创建前应用域上下文
        domainContextInitializer.applyCurrentDomain();
        // 分配桩 KB 主键
        long kbId = ID_SEQUENCE.getAndIncrement();
        // 组装 API 响应 DTO（未写 knowledge_bases 表）
        KnowledgeBaseResponse response = KnowledgeBaseResponse.builder()
                .id(kbId)
                .code(request.getCode())
                .name(request.getName())
                .description(request.getDescription())
                .chunkStrategy(request.getChunkStrategy())
                .chunkSize(request.getChunkSize())
                .chunkOverlap(request.getChunkOverlap())
                .build();
        // fire-and-forget：不 join 下游；失败仅打日志（Stub 为 Mono.empty）
        // 生产实现应改用 subscribe(onError=...) 或 boundedElastic + 重试策略
        ingestionOrchClient.notifyKnowledgeBaseUpdated(kbId).subscribe();
        // 同步返回已组装的响应
        return response;
    }
}

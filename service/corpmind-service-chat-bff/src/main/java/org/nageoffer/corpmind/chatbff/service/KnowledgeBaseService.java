package org.nageoffer.corpmind.chatbff.service;

import java.util.List;
import org.nageoffer.corpmind.chatbff.model.request.KnowledgeBaseCreateRequest;
import org.nageoffer.corpmind.chatbff.model.response.KnowledgeBaseResponse;

/**
 * 知识库领域服务：列表与创建。
 * <p>创建成功后通过 {@link org.nageoffer.corpmind.chatbff.client.IngestionOrchClient} 异步通知下游。
 * </p>
 */
public interface KnowledgeBaseService {

    /**
     * @return 当前域下知识库列表；桩实现可能为空列表
     */
    List<KnowledgeBaseResponse> list();

    /**
     * @param request 创建请求（编码、分块策略等）
     * @return 已创建知识库视图
     */
    KnowledgeBaseResponse create(KnowledgeBaseCreateRequest request);
}

package org.nageoffer.corpmind.chatbff.service;

import java.util.List;
import org.nageoffer.corpmind.chatbff.model.request.KnowledgeBaseCreateRequest;
import org.nageoffer.corpmind.chatbff.model.response.KnowledgeBaseResponse;

/** 知识库列表与创建；创建后触发对 Ingestion-Orch 的异步通知。 */
public interface KnowledgeBaseService {

    List<KnowledgeBaseResponse> list();

    KnowledgeBaseResponse create(KnowledgeBaseCreateRequest request);
}

package org.nageoffer.corpmind.chatbff.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.nageoffer.corpmind.chatbff.model.request.KnowledgeBaseCreateRequest;
import org.nageoffer.corpmind.chatbff.model.response.KnowledgeBaseResponse;
import org.nageoffer.corpmind.chatbff.service.KnowledgeBaseService;
import org.nageoffer.corpmind.chatbff.support.ApiResults;
import org.nageoffer.corpmind.convention.result.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 知识库（KB）REST API。
 * <p>路径前缀 {@code /api/kbs}；元数据对应 {@link org.nageoffer.corpmind.chatbff.dal.entity.KnowledgeBaseEntity}。
 * 创建成功后由 {@link org.nageoffer.corpmind.chatbff.client.IngestionOrchClient} 异步通知索引流水线。
 */
@RestController
@RequestMapping("/api/kbs")
public class KnowledgeBaseController {

    /** 知识库 CRUD 编排（当前为桩）。 */
    private final KnowledgeBaseService knowledgeBaseService;

    /**
     * @param knowledgeBaseService 知识库领域服务 Bean
     */
    public KnowledgeBaseController(KnowledgeBaseService knowledgeBaseService) {
        // 注入服务供 list/create 调用
        this.knowledgeBaseService = knowledgeBaseService;
    }

    /**
     * 知识库列表（分页可后续通过 query 参数扩展）。
     */
    @GetMapping
    public Result<List<KnowledgeBaseResponse>> list() {
        // 返回当前域下 KB 列表（桩可能为空）
        return ApiResults.success(knowledgeBaseService.list());
    }

    /**
     * 创建知识库并返回分块默认配置。
     *
     * @param request 见 {@link KnowledgeBaseCreateRequest} 字段说明
     */
    @PostMapping
    public Result<KnowledgeBaseResponse> create(@Valid @RequestBody KnowledgeBaseCreateRequest request) {
        // 创建 KB 并异步通知 Ingestion-Orch
        return ApiResults.success(knowledgeBaseService.create(request));
    }
}

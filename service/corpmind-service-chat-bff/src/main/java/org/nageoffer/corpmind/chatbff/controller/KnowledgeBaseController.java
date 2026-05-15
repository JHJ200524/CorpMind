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

/** 知识库（KB）管理：列表与创建，创建后会异步通知入库编排服务。 */
@RestController
@RequestMapping("/api/kbs")
public class KnowledgeBaseController {

    private final KnowledgeBaseService knowledgeBaseService;

    public KnowledgeBaseController(KnowledgeBaseService knowledgeBaseService) {
        this.knowledgeBaseService = knowledgeBaseService;
    }

    @GetMapping
    public Result<List<KnowledgeBaseResponse>> list() {
        return ApiResults.success(knowledgeBaseService.list());
    }

    @PostMapping
    public Result<KnowledgeBaseResponse> create(@Valid @RequestBody KnowledgeBaseCreateRequest request) {
        return ApiResults.success(knowledgeBaseService.create(request));
    }
}

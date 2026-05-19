package org.nageoffer.corpmind.chatbff.interfaces.rest;

import jakarta.validation.Valid;
import java.util.Map;
import org.nageoffer.corpmind.chatbff.application.service.KnowledgeBaseApplicationService;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.DocumentPreviewView;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.DocumentView;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.KnowledgeBaseCreateRequest;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.KnowledgeBaseUpdateRequest;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.KnowledgeBaseView;
import org.nageoffer.corpmind.convention.page.PageResponse;
import org.nageoffer.corpmind.convention.result.Result;
import org.nageoffer.corpmind.web.Results;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 知识库与文档 REST API（CRUD、统计、预览）。
 */
@RestController
@RequestMapping("/api/v1/knowledge-bases")
public class KnowledgeBaseController {

    private final KnowledgeBaseApplicationService knowledgeBaseApplicationService;

    public KnowledgeBaseController(KnowledgeBaseApplicationService knowledgeBaseApplicationService) {
        this.knowledgeBaseApplicationService = knowledgeBaseApplicationService;
    }

    @GetMapping
    public Result<PageResponse<KnowledgeBaseView>> list(@RequestParam(defaultValue = "1") long page,
                                                        @RequestParam(name = "page_size", defaultValue = "20") long pageSize,
                                                        @RequestParam(required = false) String keyword,
                                                        @RequestParam(required = false) String status) {
        return Results.success(knowledgeBaseApplicationService.list(page, pageSize, keyword, status));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Result<KnowledgeBaseView> create(@Valid @RequestBody KnowledgeBaseCreateRequest request) {
        return Results.success(knowledgeBaseApplicationService.create(request));
    }

    @GetMapping("/{kbId}")
    public Result<KnowledgeBaseView> get(@PathVariable Long kbId) {
        return Results.success(knowledgeBaseApplicationService.get(kbId));
    }

    @PutMapping("/{kbId}")
    public Result<KnowledgeBaseView> update(@PathVariable Long kbId,
                                            @Valid @RequestBody KnowledgeBaseUpdateRequest request) {
        return Results.success(knowledgeBaseApplicationService.update(kbId, request));
    }

    @DeleteMapping("/{kbId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long kbId) {
        knowledgeBaseApplicationService.softDelete(kbId);
    }

    @GetMapping("/{kbId}/statistics")
    public Result<Map<String, Object>> statistics(@PathVariable Long kbId) {
        return Results.success(knowledgeBaseApplicationService.statistics(kbId));
    }

    @GetMapping("/{kbId}/documents")
    public Result<PageResponse<DocumentView>> documents(@PathVariable Long kbId,
                                                        @RequestParam(defaultValue = "1") long page,
                                                        @RequestParam(name = "page_size", defaultValue = "20") long pageSize,
                                                        @RequestParam(required = false) String keyword,
                                                        @RequestParam(required = false) String status) {
        return Results.success(knowledgeBaseApplicationService.listDocuments(kbId, page, pageSize, keyword, status));
    }

    @GetMapping("/{kbId}/documents/{documentId}")
    public Result<DocumentView> document(@PathVariable Long kbId, @PathVariable Long documentId) {
        return Results.success(knowledgeBaseApplicationService.getDocument(kbId, documentId));
    }

    @GetMapping("/{kbId}/documents/{documentId}/preview")
    public Result<DocumentPreviewView> preview(@PathVariable Long kbId, @PathVariable Long documentId) {
        return Results.success(knowledgeBaseApplicationService.previewDocument(kbId, documentId));
    }

    @DeleteMapping("/{kbId}/documents/{documentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDocument(@PathVariable Long kbId, @PathVariable Long documentId) {
        knowledgeBaseApplicationService.softDeleteDocument(kbId, documentId);
    }
}

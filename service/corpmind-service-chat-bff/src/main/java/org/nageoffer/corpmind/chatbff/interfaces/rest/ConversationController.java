package org.nageoffer.corpmind.chatbff.interfaces.rest;

import jakarta.validation.Valid;
import org.nageoffer.corpmind.chatbff.application.service.ConversationApplicationService;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.ConversationCreateRequest;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.ConversationView;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.MessageView;
import org.nageoffer.corpmind.convention.page.PageResponse;
import org.nageoffer.corpmind.convention.result.Result;
import org.nageoffer.corpmind.web.Results;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 会话 REST API：列表、创建、详情、软删、历史消息分页。
 */
@RestController
@RequestMapping("/api/v1/conversations")
public class ConversationController {

    private final ConversationApplicationService conversationApplicationService;

    public ConversationController(ConversationApplicationService conversationApplicationService) {
        this.conversationApplicationService = conversationApplicationService;
    }

    @GetMapping
    public Result<PageResponse<ConversationView>> list(@RequestParam(defaultValue = "1") long page,
                                                       @RequestParam(name = "page_size", defaultValue = "20") long pageSize,
                                                       @RequestParam(name = "kb_id", required = false) Long kbId) {
        return Results.success(conversationApplicationService.list(page, pageSize, kbId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Result<ConversationView> create(@Valid @RequestBody ConversationCreateRequest request) {
        return Results.success(conversationApplicationService.create(request));
    }

    @GetMapping("/{sessionId}")
    public Result<ConversationView> get(@PathVariable Long sessionId) {
        return Results.success(conversationApplicationService.get(sessionId));
    }

    @DeleteMapping("/{sessionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long sessionId) {
        conversationApplicationService.softDelete(sessionId);
    }

    @GetMapping("/{sessionId}/messages")
    public Result<PageResponse<MessageView>> messages(@PathVariable Long sessionId,
                                                      @RequestParam(defaultValue = "1") long page,
                                                      @RequestParam(name = "page_size", defaultValue = "20") long pageSize) {
        return Results.success(conversationApplicationService.messages(sessionId, page, pageSize));
    }
}

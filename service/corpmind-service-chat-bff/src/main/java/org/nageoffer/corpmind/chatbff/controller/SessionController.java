package org.nageoffer.corpmind.chatbff.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.nageoffer.corpmind.chatbff.model.request.SessionCreateRequest;
import org.nageoffer.corpmind.chatbff.model.response.SessionResponse;
import org.nageoffer.corpmind.chatbff.service.SessionService;
import org.nageoffer.corpmind.chatbff.support.ApiResults;
import org.nageoffer.corpmind.convention.result.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 会话列表与创建：归属某知识库下的对话会话元数据。 */
@RestController
@RequestMapping("/api/sessions")
public class SessionController {

    private final SessionService sessionService;

    public SessionController(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    @GetMapping
    public Result<List<SessionResponse>> list() {
        return ApiResults.success(sessionService.list());
    }

    @PostMapping
    public Result<SessionResponse> create(@Valid @RequestBody SessionCreateRequest request) {
        return ApiResults.success(sessionService.create(request));
    }
}

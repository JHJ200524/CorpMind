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

/**
 * 会话（Session）REST API。
 * <p>路径前缀 {@code /api/sessions}；会话归属某 {@link org.nageoffer.corpmind.chatbff.dal.entity.KnowledgeBaseEntity}，
 * 与 {@link org.nageoffer.corpmind.chatbff.dal.entity.SessionEntity} 表结构对应（Service 接入 Mapper 后落库）。
 */
@RestController
@RequestMapping("/api/sessions")
public class SessionController {

    /** 会话列表与创建业务。 */
    private final SessionService sessionService;

    /**
     * @param sessionService 会话领域服务 Bean
     */
    public SessionController(SessionService sessionService) {
        // 保存服务引用供 list/create 端点使用
        this.sessionService = sessionService;
    }

    /**
     * 列出当前租户/用户下的会话摘要。
     *
     * @return {@link Result}，{@code data} 为 {@link SessionResponse} 列表（桩可能为空列表）
     */
    @GetMapping
    public Result<List<SessionResponse>> list() {
        // 查询会话列表并包装为统一成功响应
        return ApiResults.success(sessionService.list());
    }

    /**
     * 在指定知识库下创建新会话。
     *
     * @param request {@link SessionCreateRequest}，{@code kbId} 必填
     * @return 新建会话 id、标题、状态等
     */
    @PostMapping
    public Result<SessionResponse> create(@Valid @RequestBody SessionCreateRequest request) {
        // 校验通过后创建会话并返回 DTO
        return ApiResults.success(sessionService.create(request));
    }
}

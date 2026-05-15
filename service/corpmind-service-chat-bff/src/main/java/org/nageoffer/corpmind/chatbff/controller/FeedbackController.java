package org.nageoffer.corpmind.chatbff.controller;

import jakarta.validation.Valid;
import org.nageoffer.corpmind.chatbff.model.request.FeedbackCreateRequest;
import org.nageoffer.corpmind.chatbff.model.response.FeedbackResponse;
import org.nageoffer.corpmind.chatbff.service.FeedbackService;
import org.nageoffer.corpmind.chatbff.support.ApiResults;
import org.nageoffer.corpmind.convention.result.Result;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 对话质量反馈 API。
 * <p>路径前缀 {@code /api/feedback}；落库结构见 {@link org.nageoffer.corpmind.chatbff.dal.entity.FeedbackEntity}。
 */
@RestController
@RequestMapping("/api/feedback")
public class FeedbackController {

    /** 反馈写入服务。 */
    private final FeedbackService feedbackService;

    /**
     * @param feedbackService 反馈领域服务 Bean
     */
    public FeedbackController(FeedbackService feedbackService) {
        // 构造器注入
        this.feedbackService = feedbackService;
    }

    /**
     * 提交对单轮对话的评价。
     *
     * @param request {@code conversationId} 指向 {@code conversations.id}，非 sessionId
     */
    @PostMapping
    public Result<FeedbackResponse> create(@Valid @RequestBody FeedbackCreateRequest request) {
        // 持久化或桩记录后返回反馈视图
        return ApiResults.success(feedbackService.create(request));
    }
}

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

/** 用户对单轮对话的反馈（评分等）上报接口。 */
@RestController
@RequestMapping("/api/feedback")
public class FeedbackController {

    private final FeedbackService feedbackService;

    public FeedbackController(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    @PostMapping
    public Result<FeedbackResponse> create(@Valid @RequestBody FeedbackCreateRequest request) {
        return ApiResults.success(feedbackService.create(request));
    }
}

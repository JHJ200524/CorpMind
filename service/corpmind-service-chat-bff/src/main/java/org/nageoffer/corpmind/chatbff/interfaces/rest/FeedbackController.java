package org.nageoffer.corpmind.chatbff.interfaces.rest;

import jakarta.validation.Valid;
import org.nageoffer.corpmind.chatbff.application.service.FeedbackApplicationService;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.FeedbackSubmitRequest;
import org.nageoffer.corpmind.chatbff.interfaces.rest.dto.FeedbackView;
import org.nageoffer.corpmind.convention.result.Result;
import org.nageoffer.corpmind.web.Results;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 用户反馈提交 API。 */
@RestController
@RequestMapping("/api/v1/feedback")
public class FeedbackController {

    private final FeedbackApplicationService feedbackApplicationService;

    public FeedbackController(FeedbackApplicationService feedbackApplicationService) {
        this.feedbackApplicationService = feedbackApplicationService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Result<FeedbackView> submit(@Valid @RequestBody FeedbackSubmitRequest request) {
        return Results.success(feedbackApplicationService.submit(request));
    }
}

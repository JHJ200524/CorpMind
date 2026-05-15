package org.nageoffer.corpmind.chatbff.service;

import org.nageoffer.corpmind.chatbff.model.request.FeedbackCreateRequest;
import org.nageoffer.corpmind.chatbff.model.response.FeedbackResponse;

/** 用户反馈写入（当前为内存桩）。 */
public interface FeedbackService {

    FeedbackResponse create(FeedbackCreateRequest request);
}

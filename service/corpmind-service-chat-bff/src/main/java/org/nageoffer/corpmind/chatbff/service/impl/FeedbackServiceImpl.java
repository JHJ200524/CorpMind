package org.nageoffer.corpmind.chatbff.service.impl;

import java.util.concurrent.atomic.AtomicLong;
import org.nageoffer.corpmind.chatbff.model.request.FeedbackCreateRequest;
import org.nageoffer.corpmind.chatbff.model.response.FeedbackResponse;
import org.nageoffer.corpmind.chatbff.service.FeedbackService;
import org.springframework.stereotype.Service;

/** {@link FeedbackService} 桩实现：生成递增反馈记录 ID。 */
@Service
public class FeedbackServiceImpl implements FeedbackService {

    private static final AtomicLong ID_SEQUENCE = new AtomicLong(1L);

    @Override
    public FeedbackResponse create(FeedbackCreateRequest request) {
        return FeedbackResponse.builder()
                .id(ID_SEQUENCE.getAndIncrement())
                .conversationId(request.getConversationId())
                .rating(request.getRating())
                .status("RECORDED")
                .build();
    }
}

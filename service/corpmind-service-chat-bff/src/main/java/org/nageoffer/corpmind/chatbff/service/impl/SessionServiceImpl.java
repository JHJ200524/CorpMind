package org.nageoffer.corpmind.chatbff.service.impl;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.nageoffer.corpmind.chatbff.model.request.SessionCreateRequest;
import org.nageoffer.corpmind.chatbff.model.response.SessionResponse;
import org.nageoffer.corpmind.chatbff.service.SessionService;
import org.springframework.stereotype.Service;

/**
 * {@link SessionService} 桩实现：列表返回空，创建时生成递增 ID 与默认标题。
 */
@Service
public class SessionServiceImpl implements SessionService {

    private static final AtomicLong ID_SEQUENCE = new AtomicLong(1L);

    @Override
    public List<SessionResponse> list() {
        return List.of();
    }

    @Override
    public SessionResponse create(SessionCreateRequest request) {
        return SessionResponse.builder()
                .id(ID_SEQUENCE.getAndIncrement())
                .kbId(request.getKbId())
                .title(request.getTitle() == null ? "New Session" : request.getTitle())
                .status("ACTIVE")
                .build();
    }
}

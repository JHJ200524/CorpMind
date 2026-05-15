package org.nageoffer.corpmind.chatbff.service;

import java.util.List;
import org.nageoffer.corpmind.chatbff.model.request.SessionCreateRequest;
import org.nageoffer.corpmind.chatbff.model.response.SessionResponse;

/** 会话查询与创建（当前实现为内存桩，可替换为持久化）。 */
public interface SessionService {

    List<SessionResponse> list();

    SessionResponse create(SessionCreateRequest request);
}

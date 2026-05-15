package org.nageoffer.corpmind.chatbff.service;

import java.util.List;
import org.nageoffer.corpmind.chatbff.model.request.SessionCreateRequest;
import org.nageoffer.corpmind.chatbff.model.response.SessionResponse;

/**
 * 会话领域服务：列表与创建。
 * <p>当前默认实现为内存桩 {@link org.nageoffer.corpmind.chatbff.service.impl.SessionServiceImpl}。
 * </p>
 */
public interface SessionService {

    /**
     * @return 当前域下会话列表；桩实现可能为空列表
     */
    List<SessionResponse> list();

    /**
     * @param request 创建参数（知识库、标题等）
     * @return 新建会话摘要
     */
    SessionResponse create(SessionCreateRequest request);
}

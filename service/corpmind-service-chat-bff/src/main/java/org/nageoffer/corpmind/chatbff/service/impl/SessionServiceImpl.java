package org.nageoffer.corpmind.chatbff.service.impl;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.nageoffer.corpmind.chatbff.model.request.SessionCreateRequest;
import org.nageoffer.corpmind.chatbff.model.response.SessionResponse;
import org.nageoffer.corpmind.chatbff.service.SessionService;
import org.nageoffer.corpmind.user.config.DomainContextInitializer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@link SessionService} 内存桩实现：应用多租户域上下文后返回占位数据。
 */
@Service
public class SessionServiceImpl implements SessionService {

    /** 进程内单调递增，重启后 ID 会重置；勿作为跨环境唯一键。 */
    private static final AtomicLong ID_SEQUENCE = new AtomicLong(1L);

    /** 将网关透传的用户域写入线程/会话存储。 */
    private final DomainContextInitializer domainContextInitializer;

    /**
     * @param domainContextInitializer 将当前请求的域上下文写入线程/会话存储
     */
    public SessionServiceImpl(DomainContextInitializer domainContextInitializer) {
        // 列表/创建前需把网关透传的用户域写入上下文，供后续 MyBatis 租户插件使用
        this.domainContextInitializer = domainContextInitializer;
    }

    /** {@inheritDoc} */
    @Override
    @Transactional(readOnly = true)
    public List<SessionResponse> list() {
        // 从 UserTransmitFilter / ReactiveUserTransmitFilter 写入的 UserContext 解析 tenant 等
        domainContextInitializer.applyCurrentDomain();
        // TODO: SessionMapper.selectList(按 tenantId + 当前用户) — 当前无表读写
        return List.of();
    }

    /** {@inheritDoc} */
    @Override
    @Transactional
    public SessionResponse create(SessionCreateRequest request) {
        // 创建会话前应用域
        domainContextInitializer.applyCurrentDomain();
        // 生成本地会话 ID
        long sessionId = ID_SEQUENCE.getAndIncrement();
        // title 允许省略，避免前端首次进入对话时强制命名
        String title = request.getTitle() == null ? "New Session" : request.getTitle();
        // 返回会话摘要（未写 sessions 表）
        return SessionResponse.builder()
                .id(sessionId)
                .kbId(request.getKbId())
                .title(title)
                .status("ACTIVE")
                .build();
    }
}

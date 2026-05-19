package org.nageoffer.corpmind.gateway.traffic.support;

import java.util.UUID;
import org.nageoffer.corpmind.user.core.UserConstant;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 对话并发 permit 与请求链路 ID 对齐的生成器。
 */
@Component
public class PermitIdGenerator {

    /**
     * <p><b>方法职责：</b>生成 Redis 并发脚本中的幂等 permitId。</p>
     * <p><b>执行链路：</b>优先 {@code X-Request-Id} → UUID。</p>
     * <p><b>异常兜底：</b>无。</p>
     * <p><b>返回含义：</b>同一请求重试使用相同 ID 时 Lua 可识别重复占用（返回已占用成功）。</p>
     */
    public String generate(ServerHttpRequest request) {
        String requestId = request.getHeaders().getFirst(UserConstant.HEADER_X_REQUEST_ID);
        return StringUtils.hasText(requestId) ? requestId : UUID.randomUUID().toString();
    }
}

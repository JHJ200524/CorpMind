package org.nageoffer.corpmind.gateway.ratelimit;

import java.util.UUID;
import org.nageoffer.corpmind.gateway.core.UserConstant;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 聊天并发 permit 唯一标识生成器。
 * <p>优先复用请求头 {@link UserConstant#HEADER_X_REQUEST_ID}，与全链路追踪一致，便于 acquire 幂等重入；
 * 无请求 ID 时生成 UUID。
 * </p>
 */
@Component
public class PermitIdGenerator {

    /**
     * @param request 当前入站请求
     * @return Redis permit 键后缀及集合成员 ID
     */
    public String generate(ServerHttpRequest request) {
        String requestId = request.getHeaders().getFirst(UserConstant.HEADER_X_REQUEST_ID);
        return StringUtils.hasText(requestId) ? requestId : UUID.randomUUID().toString();
    }
}

package org.nageoffer.corpmind.gateway.ratelimit;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.nageoffer.corpmind.convention.result.Result;
import org.nageoffer.corpmind.gateway.core.UserConstant;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * 网关限流统一响应写入：429 过于频繁、503 依赖不可用。
 * <p>Body 使用平台 {@link Result} JSON；保证 {@link UserConstant#HEADER_X_REQUEST_ID} 回写响应头。
 * </p>
 */
@Component
public class RateLimitResponseWriter {

    private final ObjectMapper objectMapper;

    public RateLimitResponseWriter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * 写入 429 及 Retry-After、策略详情。
     */
    public Mono<Void> writeTooManyRequests(ServerWebExchange exchange,
                                           String policy,
                                           String dimension,
                                           int limit,
                                           int retryAfterSeconds) {
        return write(exchange, HttpStatus.TOO_MANY_REQUESTS, retryAfterSeconds,
                body("429", "请求过于频繁，请稍后重试", requestId(exchange), Map.of(
                        "retryAfterSeconds", retryAfterSeconds,
                        "policy", policy,
                        "dimension", dimension,
                        "limit", limit
                )));
    }

    /**
     * 写入 503（如 Redis 超时），无 Retry-After。
     */
    public Mono<Void> writeServiceUnavailable(ServerWebExchange exchange, String message) {
        return write(exchange, HttpStatus.SERVICE_UNAVAILABLE, null,
                body("503", message, requestId(exchange), null));
    }

    private Mono<Void> write(ServerWebExchange exchange,
                             HttpStatus status,
                             Integer retryAfterSeconds,
                             Result<Map<String, Object>> result) {
        // 响应已提交则不再写 body，避免 IllegalStateException
        if (exchange.getResponse().isCommitted()) {
            return Mono.empty();
        }
        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        if (retryAfterSeconds != null) {
            exchange.getResponse().getHeaders().set(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
        }
        byte[] body;
        try {
            body = objectMapper.writeValueAsBytes(result);
        } catch (JsonProcessingException exception) {
            // 序列化失败时用简单 Map 字符串兜底
            body = fallbackBody(result).getBytes(StandardCharsets.UTF_8);
        }
        DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(body);
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }

    private Result<Map<String, Object>> body(String code,
                                             String message,
                                             String requestId,
                                             Map<String, Object> data) {
        return new Result<Map<String, Object>>()
                .setCode(code)
                .setMessage(message)
                .setRequestId(requestId)
                .setData(data);
    }

    /**
     * 优先使用已有 X-Request-Id，否则生成 UUID 并写入响应头。
     */
    private String requestId(ServerWebExchange exchange) {
        String requestId = exchange.getResponse().getHeaders().getFirst(UserConstant.HEADER_X_REQUEST_ID);
        if (requestId == null) {
            requestId = exchange.getRequest().getHeaders().getFirst(UserConstant.HEADER_X_REQUEST_ID);
        }
        if (requestId == null) {
            requestId = UUID.randomUUID().toString();
        }
        exchange.getResponse().getHeaders().set(UserConstant.HEADER_X_REQUEST_ID, requestId);
        return requestId;
    }

    private String fallbackBody(Result<Map<String, Object>> result) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("code", result.getCode());
        payload.put("message", result.getMessage());
        payload.put("requestId", result.getRequestId());
        payload.put("data", result.getData());
        return payload.toString();
    }
}

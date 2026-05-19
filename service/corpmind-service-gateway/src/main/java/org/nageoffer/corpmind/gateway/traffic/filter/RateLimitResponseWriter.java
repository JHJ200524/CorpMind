package org.nageoffer.corpmind.gateway.traffic.filter;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.nageoffer.corpmind.convention.result.Result;
import org.nageoffer.corpmind.user.core.UserConstant;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * 限流/并发拒绝时的统一 JSON 响应写入器。
 */
@Component
public class RateLimitResponseWriter {

    private final ObjectMapper objectMapper;

    public RateLimitResponseWriter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * <p><b>方法职责：</b>输出业务可读的 429 及策略元数据，指导客户端退避重试。</p>
     * <p><b>执行链路：</b>组装 {@link Result}（code=429）→ {@link #write}。</p>
     * <p><b>异常兜底：</b>委托 {@link #write} 处理序列化失败。</p>
     * <p><b>返回含义：</b>响应写入完成后的 {@code Mono<Void>}；不再进入 Gateway 路由。</p>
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
     * <p><b>方法职责：</b>在限流依赖不可用时返回 503，与 QPS/并发 fail-closed 策略对齐。</p>
     * <p><b>执行链路：</b>组装 {@link Result}（code=503）→ {@link #write}（无 Retry-After）。</p>
     * <p><b>异常兜底：</b>同 {@link #write}。</p>
     * <p><b>返回含义：</b>写毕响应的 {@code Mono<Void>}。</p>
     */
    public Mono<Void> writeServiceUnavailable(ServerWebExchange exchange, String message) {
        return write(exchange, HttpStatus.SERVICE_UNAVAILABLE, null,
                body("503", message, requestId(exchange), null));
    }

    /**
     * <p><b>方法职责：</b>将 {@link Result} 序列化为 JSON 并写入响应流。</p>
     * <p><b>执行链路：</b>已 commit 则短路 → 设 status/Content-Type/Retry-After → Jackson 序列化 → {@code writeWith}。</p>
     * <p><b>异常兜底：</b>{@link JsonProcessingException} 时使用 {@link #fallbackBody} 纯文本兜底，仍返回 200 长度非空 body。</p>
     * <p><b>返回含义：</b>{@code Mono.empty()} 表示响应已提交无需写入；否则为 write 完成信号。</p>
     */
    private Mono<Void> write(ServerWebExchange exchange,
                             HttpStatus status,
                             Integer retryAfterSeconds,
                             Result<Map<String, Object>> result) {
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
            body = fallbackBody(result).getBytes(StandardCharsets.UTF_8);
        }
        DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(body);
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }

    /** @return 填充 code/message/requestId/data 的 {@link Result} 实例。 */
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
     * <p><b>方法职责：</b>保证响应体携带可关联的 requestId。</p>
     * <p><b>执行链路：</b>响应头 → 请求头 → UUID；并回写响应头。</p>
     * <p><b>异常兜底：</b>无。</p>
     * <p><b>返回含义：</b>非空 requestId 字符串。</p>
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

    /** @return Jackson 失败时的简易 JSON 风格字符串（非严格 JSON）。 */
    private String fallbackBody(Result<Map<String, Object>> result) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("code", result.getCode());
        payload.put("message", result.getMessage());
        payload.put("requestId", result.getRequestId());
        payload.put("data", result.getData());
        return payload.toString();
    }
}

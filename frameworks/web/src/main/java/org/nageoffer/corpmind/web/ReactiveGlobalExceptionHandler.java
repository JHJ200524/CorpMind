package org.nageoffer.corpmind.web;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.nageoffer.corpmind.convention.errorcode.BaseErrorCode;
import org.nageoffer.corpmind.convention.exception.AbstractException;
import org.nageoffer.corpmind.convention.result.Result;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebExceptionHandler;
import reactor.core.publisher.Mono;

/**
 * WebFlux 全局异常处理器：校验失败、{@link org.nageoffer.corpmind.convention.exception.AbstractException} 与兜底错误。
 */
@Order(-2)
public class ReactiveGlobalExceptionHandler implements WebExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ReactiveGlobalExceptionHandler.class);

    /** {@inheritDoc} */
    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        if (exchange.getResponse().isCommitted()) {
            return Mono.error(ex);
        }
        if (ex instanceof WebExchangeBindException bindException) {
            String message = Optional.ofNullable(bindException.getFieldError())
                    .map(FieldError::getDefaultMessage)
                    .orElse(BaseErrorCode.CLIENT_ERROR.message());
            log.error("[{}] {} [ex] {}", exchange.getRequest().getMethod(), getUrl(exchange.getRequest()), message);
            return write(exchange, Results.failure(BaseErrorCode.CLIENT_ERROR.code(), message), HttpStatus.BAD_REQUEST);
        }
        if (ex instanceof AbstractException abstractException) {
            log.error("[{}] {} [ex] {}", exchange.getRequest().getMethod(), getUrl(exchange.getRequest()), abstractException.toString(), ex.getCause());
            return write(exchange, Results.failure(abstractException), HttpStatus.OK);
        }
        log.error("[{}] {} ", exchange.getRequest().getMethod(), getUrl(exchange.getRequest()), ex);
        return write(exchange, Results.failure(), HttpStatus.INTERNAL_SERVER_ERROR);
    }

    /** 写入简化 JSON 响应体（避免引入额外编解码依赖）。 */
    private Mono<Void> write(ServerWebExchange exchange, Result<Void> result, HttpStatus status) {
        String json = "{\"code\":\"" + sanitize(result.getCode())
                + "\",\"message\":\"" + sanitize(result.getMessage())
                + "\",\"requestId\":\"" + sanitize(result.getRequestId()) + "\"}";
        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        return exchange.getResponse()
                .writeWith(Mono.just(exchange.getResponse().bufferFactory().wrap(json.getBytes(StandardCharsets.UTF_8))));
    }

    /** 转义 JSON 字符串中的双引号。 */
    private String sanitize(String value) {
        return value == null ? "" : value.replace("\"", "'");
    }

    /** 请求完整 URI 字符串。 */
    private String getUrl(ServerHttpRequest request) {
        return request.getURI().toString();
    }
}

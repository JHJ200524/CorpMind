package org.nageoffer.corpmind.idempotency.support;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.Objects;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.nageoffer.corpmind.convention.exception.ClientException;
import org.nageoffer.corpmind.convention.result.Result;
import org.nageoffer.corpmind.idempotency.annotation.Idempotent;
import org.nageoffer.corpmind.idempotency.core.IdempotencyConflictStrategy;
import org.nageoffer.corpmind.idempotency.core.IdempotencyScope;
import org.nageoffer.corpmind.idempotency.core.IdempotencyState;
import org.nageoffer.corpmind.idempotency.core.RedisIdempotencyRepository;
import org.nageoffer.corpmind.idempotency.core.StoredIdempotencyRecord;
import org.nageoffer.corpmind.observability.CurrentRequestMetadata;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;

/**
 * 环绕 {@link Idempotent} 标注方法：抢占 PROCESSING、执行业务、成功缓存 Result。
 */
@Aspect
public class IdempotencyAspect {

    private final RedisIdempotencyRepository repository;

    /**
     * @param repository Redis 幂等存储
     */
    public IdempotencyAspect(RedisIdempotencyRepository repository) {
        this.repository = repository;
    }

    /**
     * 幂等切面入口。
     *
     * @param joinPoint  被拦截方法
     * @param idempotent 注解配置
     */
    @Around("@annotation(idempotent)")
    public Object around(ProceedingJoinPoint joinPoint, Idempotent idempotent) throws Throwable {
        String headerValue = extractHeader(joinPoint.getArgs(), idempotent.headerName());
        if (!StringUtils.hasText(headerValue)) {
            throw new ClientException("missing idempotency key");
        }
        String scopedKey = scopeKey(idempotent.scope(), headerValue);
        if (!repository.markProcessing(scopedKey, CurrentRequestMetadata.requestId(), idempotent.ttlSeconds())) {
            StoredIdempotencyRecord existing = repository.get(scopedKey)
                    .orElseThrow(() -> new ClientException("duplicate request"));
            if (existing.state() == IdempotencyState.SUCCEEDED
                    && idempotent.conflictStrategy() == IdempotencyConflictStrategy.RETURN_CACHED
                    && StringUtils.hasText(existing.responseJson())) {
                return repository.deserializeResult(existing.responseJson());
            }
            throw new ClientException(existing.state() == IdempotencyState.PROCESSING
                    ? "request is already processing"
                    : "request already handled");
        }

        try {
            Object result = joinPoint.proceed();
            if (result instanceof Result<?> resultBody) {
                repository.markSucceeded(scopedKey, resultBody, idempotent.ttlSeconds());
            }
            return result;
        } catch (Throwable throwable) {
            repository.markFailed(scopedKey, CurrentRequestMetadata.requestId(), idempotent.ttlSeconds());
            throw throwable;
        }
    }

    /** 从方法参数中的 Servlet/Reactive 请求对象读取幂等头。 */
    private String extractHeader(Object[] args, String headerName) {
        return Arrays.stream(args)
                .map(argument -> {
                    if (argument instanceof ServerHttpRequest serverHttpRequest) {
                        return serverHttpRequest.getHeaders().getFirst(headerName);
                    }
                    if (argument instanceof ServerWebExchange exchange) {
                        return exchange.getRequest().getHeaders().getFirst(headerName);
                    }
                    if (argument instanceof HttpServletRequest servletRequest) {
                        return servletRequest.getHeader(headerName);
                    }
                    return null;
                })
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    /** 生成带作用域前缀的 Redis 逻辑键。 */
    private String scopeKey(IdempotencyScope scope, String headerValue) {
        String scopeValue = switch (scope) {
            case REQUEST -> CurrentRequestMetadata.requestId();
            case USER -> CurrentRequestMetadata.userId();
            case DOMAIN -> CurrentRequestMetadata.domainId();
        };
        return scope.name().toLowerCase() + ":" + (scopeValue == null ? "anonymous" : scopeValue) + ":" + headerValue;
    }
}

package org.nageoffer.corpmind.user.filter;

import org.nageoffer.corpmind.user.core.UserConstant;
import org.nageoffer.corpmind.user.core.UserContext;
import org.nageoffer.corpmind.user.core.UserInfoDTO;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

public class ReactiveUserTransmitFilter implements WebFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        if (UserHeaderSupport.isExcludeUrl(exchange.getRequest().getPath().value())) {
            return chain.filter(exchange);
        }

        UserInfoDTO userInfo = UserHeaderSupport.validateAndBuild(
                exchange.getRequest().getHeaders().getFirst(UserConstant.HEADER_X_USER_ID),
                exchange.getRequest().getHeaders().getFirst(UserConstant.HEADER_X_ROLE_CODES),
                exchange.getRequest().getHeaders().getFirst(UserConstant.HEADER_X_DOMAIN_ID),
                exchange.getRequest().getHeaders().getFirst(UserConstant.HEADER_X_DEPT_ID),
                exchange.getRequest().getHeaders().getFirst(UserConstant.HEADER_X_REQUEST_ID)
        );
        if (userInfo == null) {
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }

        UserContext.setUser(userInfo);
        return chain.filter(exchange)
                .doFinally(signalType -> UserContext.removeUser());
    }

    @Override
    public int getOrder() {
        return 100;
    }
}

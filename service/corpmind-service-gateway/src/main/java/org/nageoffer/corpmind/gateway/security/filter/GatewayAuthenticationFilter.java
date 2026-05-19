package org.nageoffer.corpmind.gateway.security.filter;

import java.util.List;
import java.util.UUID;

import org.nageoffer.corpmind.gateway.config.FilterOrders;
import org.nageoffer.corpmind.gateway.security.client.TokenIntrospectionClient;
import org.nageoffer.corpmind.gateway.security.model.AccessTokenPrincipal;
import org.nageoffer.corpmind.gateway.security.permission.RouteAuthorizationService;
import org.nageoffer.corpmind.user.core.UserConstant;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * 网关统一认证过滤器
 * 作用：所有请求经过网关时，统一校验登录令牌、检查权限，
 * 并把用户信息传给后面的微服务，不用每个服务都写登录校验
 */
@Component
public class GatewayAuthenticationFilter implements WebFilter, Ordered {

    /**
     * 白名单路径
     * 这些地址不用登录、不用带token就能直接访问
     */
    private static final List<String> PUBLIC_PATHS = List.of(
            "/actuator/health",
            "/actuator/info",
            "/api/v1/auth/login",
            "/api/v1/auth/refresh",
            "/api/v1/auth/oauth/wechat/authorize-url",
            "/api/v1/auth/oauth/wechat/callback"
    );

    // 路径匹配工具，用来判断请求地址是否在白名单里
    private final AntPathMatcher antPathMatcher = new AntPathMatcher();

    // token校验客户端，用来验证token是否有效
    private final TokenIntrospectionClient tokenIntrospectionClient;

    // 权限校验服务，判断用户能不能访问当前接口
    private final RouteAuthorizationService routeAuthorizationService;

    /**
     * 构造方法：Spring自动注入依赖
     */
    public GatewayAuthenticationFilter(TokenIntrospectionClient tokenIntrospectionClient,
                                       RouteAuthorizationService routeAuthorizationService) {
        this.tokenIntrospectionClient = tokenIntrospectionClient;
        this.routeAuthorizationService = routeAuthorizationService;
    }

    /**
     * 过滤器核心方法：所有请求都会先走这里
     * 流程：
     * 1. 如果是白名单/OPTIONS预检请求 → 直接放行
     * 2. 检查请求头有没有带Bearer token → 没有就返回401未登录
     * 3. 校验token是否有效 → 无效返回401
     * 4. 校验通过 → 检查权限 → 传递用户信息给下游服务
     */
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        // 获取当前请求的地址和请求方式（GET/POST等）
        String path = exchange.getRequest().getPath().value();
        String method = exchange.getRequest().getMethod() == null ? "" : exchange.getRequest().getMethod().name();

        // 1. OPTIONS请求（跨域预检）或者白名单地址 → 直接放行
        if (HttpMethod.OPTIONS.matches(method) || isPublicPath(path)) {
            return chain.filter(exchange);
        }

        // 2. 获取请求头里的token
        String authorization = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);

        // 没有token 或者 token格式不是 Bearer xxx → 返回401未登录
        if (!StringUtils.hasText(authorization) || !authorization.startsWith("Bearer ")) {
            return unauthorized(exchange);
        }

        // 截取掉"Bearer "，拿到真正的token
        String accessToken = authorization.substring(7).trim();

        // token为空 → 返回401
        if (!StringUtils.hasText(accessToken)) {
            return unauthorized(exchange);
        }

        // 3. 调用token校验服务，验证token是否有效
        // 验证成功 → 进入权限校验
        // 验证失败 → 统一返回401
        return tokenIntrospectionClient.introspect(accessToken)
                .flatMap(principal -> authorize(exchange, chain, principal, accessToken, method, path))
                .onErrorResume(error -> unauthorized(exchange));
    }

    /**
     * 权限校验 + 透传用户信息
     * 1. 检查当前用户有没有权限访问这个接口
     * 2. 生成/复用请求ID，方便全链路日志排查
     * 3. 把用户ID、部门ID、角色等信息放到请求头里，传给后面的微服务
     * 4. 把用户登录信息交给SpringSecurity管理
     */
    private Mono<Void> authorize(ServerWebExchange exchange,
                                 WebFilterChain chain,
                                 AccessTokenPrincipal principal,
                                 String accessToken,
                                 String method,
                                 String path) {

        // 1. 权限校验：当前用户角色能不能访问这个接口 → 不能就返回403无权限
        if (!routeAuthorizationService.isAllowed(path, method, principal.getRoleCodes())) {
            exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
            return exchange.getResponse().setComplete();
        }

        // 2. 生成请求ID（如果前端传了就用前端的，没传就自己生成一个）
        String requestId = firstNonBlank(
                exchange.getRequest().getHeaders().getFirst(UserConstant.HEADER_X_REQUEST_ID),
                UUID.randomUUID().toString()
        );

        // 3. 重新构造请求头，把用户信息放进去，传给微服务
        ServerHttpRequest mutatedRequest = exchange.getRequest().mutate()
                .header(UserConstant.HEADER_X_USER_ID, safe(principal.getUserId()))       // 用户ID
                .header(UserConstant.HEADER_X_DOMAIN_ID, safe(principal.getDomainId()))   // 域ID
                .header(UserConstant.HEADER_X_DEPT_ID, safe(principal.getDeptId()))       // 部门ID
                .header(UserConstant.HEADER_X_ROLE_CODES, String.join(",", principal.getRoleCodes())) // 角色列表
                .header(UserConstant.HEADER_X_REQUEST_ID, requestId)                     // 请求ID
                .build();

        // 把请求ID也放到响应头里
        exchange.getResponse().getHeaders().set(UserConstant.HEADER_X_REQUEST_ID, requestId);

        // 4. 把用户信息交给SpringSecurity，标记为已登录
        UsernamePasswordAuthenticationToken authentication = UsernamePasswordAuthenticationToken.authenticated(
                principal,    // 登录成功的用户信息（userId、角色、部门等）
                accessToken,  // 当前用户的token（当作用户“密码凭证”）
                AuthorityUtils.createAuthorityList(principal.getRoleCodes().stream()
                        .map(role -> "ROLE_" + role)
                        .toArray(String[]::new))   // 用户拥有的角色（Spring Security 格式）
        );

        // 放行请求，带着新的请求头和登录信息继续走
        return chain.filter(exchange.mutate().request(mutatedRequest).build())
                .contextWrite(ReactiveSecurityContextHolder.withAuthentication(authentication));
    }

    /**
     * 判断当前请求地址是否在白名单里
     */
    private boolean isPublicPath(String path) {
        return PUBLIC_PATHS.stream().anyMatch(pattern -> antPathMatcher.match(pattern, path));
    }

    /**
     * 返回401未登录状态，直接结束请求
     */
    private Mono<Void> unauthorized(ServerWebExchange exchange) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        return exchange.getResponse().setComplete();
    }

    /**
     * 工具方法：空值安全处理
     * 如果传入null，返回空字符串，避免请求头出问题
     */
    private String safe(String value) {
        return value == null ? "" : value;
    }

    /**
     * 工具方法：优先用第一个值，为空就用默认值
     */
    private String firstNonBlank(String value, String fallback) {
        return StringUtils.hasText(value) ? value : fallback;
    }

    /**
     * 设置过滤器执行顺序
     */
    @Override
    public int getOrder() {
        return FilterOrders.AUTHENTICATION;
    }
}
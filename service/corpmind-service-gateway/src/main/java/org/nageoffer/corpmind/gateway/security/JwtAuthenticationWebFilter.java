package org.nageoffer.corpmind.gateway.security;

import java.util.List;
import java.util.UUID;
import org.nageoffer.corpmind.convention.exception.ClientException;
import org.nageoffer.corpmind.gateway.core.UserConstant;
import org.nageoffer.corpmind.gateway.model.GatewayUserPrincipal;
import org.nageoffer.corpmind.gateway.service.AuthService;
import org.nageoffer.corpmind.gateway.service.RouteAuthorizationService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * 网关核心认证鉴权过滤器
 * 核心功能：
 * 1. 放行跨域OPTIONS请求和公开接口
 * 2. 校验请求头中的Bearer Token合法性
 * 3. 解析Token获取用户身份信息
 * 4. 基于【路径+请求方法+用户角色】做路由级权限校验
 * 5. 向下游服务透传用户/租户/请求ID等自定义请求头
 * 6. 向Spring Security响应式上下文注入认证信息
 * 配合{@link GatewayHeaderSanitizingWebFilter}防止客户端伪造请求头
 * 技术栈：Spring Cloud Gateway + Spring Security 响应式 + JWT
 *
 * @author 系统自动生成
 */
@Component
public class JwtAuthenticationWebFilter implements WebFilter {

    /**
     * 无需登录认证的公开接口路径列表
     * 包含：健康检查、登录、刷新Token、微信OAuth相关接口
     */
    private static final List<String> PUBLIC_PATHS = List.of(
            "/actuator/health",
            "/actuator/info",
            "/api/v1/auth/login",
            "/api/v1/auth/refresh",
            "/api/v1/auth/oauth/wechat/authorize-url",
            "/api/v1/auth/oauth/wechat/callback"
    );

    /**
     * 认证服务：负责解析JWT Token，转换为网关用户主体对象
     */
    private final AuthService authService;

    /**
     * 路由授权服务：负责校验【当前路径+请求方法】是否允许用户角色访问
     */
    private final RouteAuthorizationService routeAuthorizationService;

    /**
     * 构造函数：依赖注入核心服务
     * @param authService 认证服务，解析Token为用户信息
     * @param routeAuthorizationService 路由权限校验服务
     */
    public JwtAuthenticationWebFilter(AuthService authService,
                                      RouteAuthorizationService routeAuthorizationService) {
        this.authService = authService;
        this.routeAuthorizationService = routeAuthorizationService;
    }

    /**
     * 过滤器核心执行方法（WebFlux响应式编程）
     * 流程：放行公开接口 → 校验Token → 解析用户 → 权限校验 → 透传请求头 → 注入安全上下文 → 放行
     *
     * @param exchange 请求响应交换对象（封装了请求、响应、上下文等信息）
     * @param chain 过滤器链，用于传递请求给下一个过滤器
     * @return Mono<Void> 响应式异步执行结果
     */
    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        // 1. 获取当前请求的HTTP方法和请求路径
        String method = exchange.getRequest().getMethod().name();
        String path = exchange.getRequest().getPath().value();

        // 2. 放行：跨域预检OPTIONS请求 + 公开接口路径
        if (HttpMethod.OPTIONS.matches(method) || PUBLIC_PATHS.contains(path)) {
            return chain.filter(exchange);
        }

        // 3. 从请求头获取Authorization认证头
        String authorization = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        // 校验：认证头为空 或 不是以Bearer开头 → 返回401未授权
        if (!StringUtils.hasText(authorization) || !authorization.startsWith("Bearer ")) {
            return unauthorized(exchange);
        }

        // 截取Token（去掉"Bearer "前缀，长度为7）
        String token = authorization.substring(7).trim();
        // 校验：Token为空 → 返回401未授权
        if (!StringUtils.hasText(token)) {
            return unauthorized(exchange);
        }

        GatewayUserPrincipal principal;
        try {
            // 4. 调用认证服务，解析Token获取用户核心信息（用户ID、角色等）
            principal = authService.parseCurrentUser(token);
        } catch (ClientException exception) {
            // 解析失败（Token过期/非法/无效）→ 返回401未授权
            return unauthorized(exchange);
        }

        // 5. 路由权限校验：判断当前用户角色是否有权限访问该路径+请求方法
        if (!routeAuthorizationService.isAllowed(path, method, principal.roleCodes())) {
            // 无权限 → 设置403 Forbidden状态码，直接结束响应
            exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
            return exchange.getResponse().setComplete();
        }

        // 6. 生成全局唯一请求ID，用于全链路日志追踪
        String requestId = UUID.randomUUID().toString();
        // 构建带请求ID的用户主体对象（透传给下游服务）
        GatewayUserPrincipal requestScopedPrincipal = GatewayUserPrincipal.builder()
                .userId(principal.userId())
                .username(principal.username())
                .displayName(principal.displayName())
                .domainId(principal.domainId())
                .deptId(principal.deptId())
                .roleCodes(principal.roleCodes())
                .tokenVersion(principal.tokenVersion())
                .requestId(requestId)
                .jti(principal.jti())
                .build();

        // 7. 构建Spring Security认证对象（已认证状态）
        // 格式：用户主体 + Token凭证 + 角色权限（前缀ROLE_是Spring Security规范）
        UsernamePasswordAuthenticationToken authentication = UsernamePasswordAuthenticationToken.authenticated(
                requestScopedPrincipal,
                token,
                AuthorityUtils.createAuthorityList(principal.roleCodes().stream()
                        .map(role -> "ROLE_" + role)
                        .toArray(String[]::new))
        );

        // 8. 改写请求头：向下游微服务透传用户、租户、部门、角色、请求ID等信息
        ServerHttpRequest mutatedRequest = exchange.getRequest().mutate()
                .header(UserConstant.HEADER_X_USER_ID, requestScopedPrincipal.userId())
                .header(UserConstant.HEADER_X_DOMAIN_ID, requestScopedPrincipal.domainId())
                .header(UserConstant.HEADER_X_DEPT_ID, requestScopedPrincipal.deptId())
                .header(UserConstant.HEADER_X_ROLE_CODES, String.join(",", requestScopedPrincipal.roleCodes()))
                .header(UserConstant.HEADER_X_REQUEST_ID, requestId)
                .build();

        // 响应头也写入请求ID，方便前端追踪
        exchange.getResponse().getHeaders().set(UserConstant.HEADER_X_REQUEST_ID, requestId);

        // 9. 执行过滤器链 + 向Spring Security响应式上下文注入认证信息
        return chain.filter(exchange.mutate().request(mutatedRequest).build())
                .contextWrite(ReactiveSecurityContextHolder.withAuthentication(authentication));
    }

    /**
     * 统一返回【401 Unauthorized】未授权响应
     * 仅设置状态码，不返回业务JSON，由前端根据状态码处理
     *
     * @param exchange 请求响应交换对象
     * @return Mono<Void> 结束响应的异步结果
     */
    private Mono<Void> unauthorized(ServerWebExchange exchange) {
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        return exchange.getResponse().setComplete();
    }
}
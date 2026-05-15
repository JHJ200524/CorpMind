package org.nageoffer.corpmind.gateway.security;

import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

/**
 * Spring Cloud Gateway（WebFlux）安全入口：无状态、关闭 Session，挂载 JWT 认证过滤器并配置 CORS 与路径放行规则。
 */
@Configuration
@EnableWebFluxSecurity
public class GatewaySecurityConfig {

    /**
     * 构建网关安全过滤器链：禁用会话式认证、放行健康检查与登录/刷新等公开端点，其余请求需已认证。
     *
     * @param http                         Spring Security 响应式 HTTP 安全配置入口
     * @param jwtAuthenticationWebFilter   自定义 JWT 解析与鉴权过滤器，插在认证阶段执行
     * @return 供 WebFlux 注册使用的 {@link SecurityWebFilterChain}
     */
    @Bean
    public SecurityWebFilterChain gatewaySecurityFilterChain(ServerHttpSecurity http,
                                                             JwtAuthenticationWebFilter jwtAuthenticationWebFilter) {
        return http
                // 无 Session、无表单/HTTP Basic；认证完全依赖 JWT 过滤器
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
                // 与 JwtAuthenticationWebFilter.PUBLIC_PATHS 对齐的 permitAll 端点
                .authorizeExchange(exchange -> exchange
                        .pathMatchers("/actuator/health", "/actuator/info").permitAll()
                        .pathMatchers(HttpMethod.OPTIONS).permitAll()
                        .pathMatchers("/api/v1/auth/login").permitAll()
                        .pathMatchers("/api/v1/auth/refresh").permitAll()
                        .pathMatchers("/api/v1/auth/oauth/wechat/authorize-url").permitAll()
                        .pathMatchers("/api/v1/auth/oauth/wechat/callback").permitAll()
                        .anyExchange().authenticated())
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .addFilterAt(jwtAuthenticationWebFilter, SecurityWebFiltersOrder.AUTHENTICATION)
                .build();
    }

    /**
     * 全局 CORS 配置源：允许任意来源/方法/请求头，不携带 Cookie（与无状态 JWT 网关模型一致）。
     *
     * @return 注册在 {@code /**} 路径模式下的 {@link CorsConfigurationSource}
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(List.of("*"));
        configuration.setAllowedMethods(List.of("*"));
        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(false);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}


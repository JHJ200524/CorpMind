package org.nageoffer.corpmind.user.filter;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.nageoffer.corpmind.user.core.UserConstant;
import org.nageoffer.corpmind.user.core.UserContext;
import org.nageoffer.corpmind.user.core.UserInfoDTO;
import org.springframework.http.HttpStatus;

/**
 * Servlet 过滤器：解析网关身份头并绑定 {@link org.nageoffer.corpmind.user.core.UserContext}。
 */
public class UserTransmitFilter implements Filter {

    /** {@inheritDoc} */
    @Override
    public void doFilter(ServletRequest servletRequest,
                         ServletResponse servletResponse,
                         FilterChain filterChain) throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) servletRequest;
        HttpServletResponse response = (HttpServletResponse) servletResponse;
        if (UserHeaderSupport.isExcludeUrl(request.getRequestURI())) {
            filterChain.doFilter(servletRequest, servletResponse);
            return;
        }

        UserInfoDTO userInfo = UserHeaderSupport.validateAndBuild(
                request.getHeader(UserConstant.HEADER_X_USER_ID),
                request.getHeader(UserConstant.HEADER_X_ROLE_CODES),
                request.getHeader(UserConstant.HEADER_X_DOMAIN_ID),
                request.getHeader(UserConstant.HEADER_X_DEPT_ID),
                request.getHeader(UserConstant.HEADER_X_REQUEST_ID)
        );
        if (userInfo == null) {
            response.sendError(HttpStatus.UNAUTHORIZED.value(), "Missing or malformed gateway identity headers");
            return;
        }

        UserContext.setUser(userInfo);
        try {
            filterChain.doFilter(servletRequest, servletResponse);
        } finally {
            UserContext.removeUser();
        }
    }
}

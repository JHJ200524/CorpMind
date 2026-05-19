package org.nageoffer.corpmind.auth.interfaces.rest;

import org.nageoffer.corpmind.auth.domain.error.AuthErrorCode;
import org.nageoffer.corpmind.convention.exception.ClientException;
import org.nageoffer.corpmind.convention.result.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 微信 OAuth 占位接口：统一返回未启用，供网关公开路径探测。
 */
@RestController
@RequestMapping("/api/v1/auth/oauth/wechat")
public class UnsupportedOauthController {

    /**
     * <p><b>方法职责：</b>占位授权 URL，提示 OAuth 未实现。</p>
     * <p><b>异常兜底：</b>固定抛 {@link AuthErrorCode#OAUTH_NOT_ENABLED}。</p>
     */
    @GetMapping("/authorize-url")
    public Result<Void> authorizeUrl() {
        throw new ClientException(AuthErrorCode.OAUTH_NOT_ENABLED);
    }

    /**
     * <p><b>方法职责：</b>占位回调，提示 OAuth 未实现。</p>
     */
    @GetMapping("/callback")
    public Result<Void> callback() {
        throw new ClientException(AuthErrorCode.OAUTH_NOT_ENABLED);
    }
}

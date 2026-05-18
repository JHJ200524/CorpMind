

package org.nageoffer.corpmind.convention.exception;

import lombok.Getter;
import org.nageoffer.corpmind.convention.errorcode.IErrorCode;
import org.springframework.util.StringUtils;

import java.util.Optional;

/**
 * 抽象项目中三类异常体系，客户端异常、服务端异常以及远程服务调用异常
 */
@Getter
public abstract class AbstractException extends RuntimeException {

    /** 业务错误码，与 {@link IErrorCode#code()} 对齐。 */
    public final String errorCode;

    /** 面向调用方的错误描述。 */
    public final String errorMessage;

    /**
     * @param message   可选覆盖消息
     * @param throwable 原因
     * @param errorCode 错误码契约
     */
    public AbstractException(String message, Throwable throwable, IErrorCode errorCode) {
        super(message, throwable);
        this.errorCode = errorCode.code();
        this.errorMessage = Optional.ofNullable(StringUtils.hasLength(message) ? message : null).orElse(errorCode.message());
    }
}

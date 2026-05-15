package org.nageoffer.corpmind.convention.errorcode;

import java.io.Serializable;

/**
 * 错误码契约接口。所有业务异常码必须实现此接口。
 * 设计目的：让领域层不依赖任何 HTTP 或框架概念，只认识 ErrorCode。
 */
public interface IErrorCode extends Serializable {
    /**
     * 错误码，全局唯一，如 "A001001"
     * 规则：A(服务标识) + 001(模块) + 001(序号)
     */
    String code();

    /**
     * 默认错误消息（中文/英文基线）
     */
    String message();

    /**
     * HTTP 状态码映射（可选，由网关层或 starter-web 消费）
     */
    default int httpStatus() {
        return 500;
    }
}
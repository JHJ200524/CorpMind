package org.nageoffer.corpmind.chatbff.support;

import org.nageoffer.corpmind.convention.result.Result;

/** 将领域结果封装为统一 {@link Result} 响应的便捷工厂（成功码与 data）。 */
public final class ApiResults {

    private ApiResults() {
    }

    public static Result<Void> success() {
        return new Result<Void>().setCode(Result.SUCCESS_CODE);
    }

    public static <T> Result<T> success(T data) {
        return new Result<T>().setCode(Result.SUCCESS_CODE).setData(data);
    }
}

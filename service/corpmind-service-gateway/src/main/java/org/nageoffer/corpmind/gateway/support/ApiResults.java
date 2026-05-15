package org.nageoffer.corpmind.gateway.support;

import org.nageoffer.corpmind.convention.result.Result;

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

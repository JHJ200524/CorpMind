package org.nageoffer.corpmind.chatbff.support;

import org.nageoffer.corpmind.convention.result.Result;

/**
 * 将领域结果封装为统一 {@link Result} 响应的便捷工厂（成功码与 data）。
 * <p>Chat-BFF 非 SSE 接口均通过本类返回，与网关/前端约定一致的成功码。
 * </p>
 */
public final class ApiResults {

    private ApiResults() {
        // 工具类：仅提供静态工厂，避免被 Spring 误当作 Bean 实例化
    }

    /**
     * 无 payload 的成功响应。
     * <p>约定：{@code code} = {@link Result#SUCCESS_CODE}，{@code message} 保持默认/null，
     * 前端以 code 判断成功即可，无需解析 data。
     */
    public static Result<Void> success() {
        // 构造空 data 的成功 Result
        Result<Void> result = new Result<Void>();
        // 写入平台统一成功码
        result.setCode(Result.SUCCESS_CODE);
        return result;
    }

    /**
     * 携带业务体的成功响应。
     *
     * @param data 控制器/服务层已组装好的 DTO 或集合；允许为 null（由调用方约定是否允许）
     */
    public static <T> Result<T> success(T data) {
        // 构造泛型 Result 实例
        Result<T> result = new Result<T>();
        // 设置成功码
        result.setCode(Result.SUCCESS_CODE);
        // 挂载业务 payload
        result.setData(data);
        return result;
    }
}

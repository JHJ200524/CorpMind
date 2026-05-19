package org.nageoffer.corpmind.ingestionorch.application.support;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.nageoffer.corpmind.convention.page.PageResponse;

/**
 * 分页参数归一化与 {@link PageResponse} 封装，避免非法页码或过大 pageSize 冲击数据库。
 */
public final class PageSupport {

    private static final long DEFAULT_PAGE = 1L;
    private static final long DEFAULT_PAGE_SIZE = 20L;
    private static final long MAX_PAGE_SIZE = 100L;

    private PageSupport() {
    }

    /**
     * 将请求页码、每页条数裁剪到合法区间后构造 MyBatis-Plus {@link Page}。
     *
     * @param page     页码，从 1 起；非法或非正数时使用默认值
     * @param pageSize 每页条数；非法或非正数时使用默认值，且不超过上限
     * @param <T>      记录类型
     */
    public static <T> Page<T> page(long page, long pageSize) {
        long normalizedPage = page <= 0 ? DEFAULT_PAGE : page;
        long normalizedPageSize = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        return Page.of(normalizedPage, normalizedPageSize);
    }

    /**
     * 将 MyBatis-Plus 分页结果转为统一 API 分页响应结构。
     *
     * @param page 查询结果页
     * @param <T>  记录类型
     */
    public static <T> PageResponse<T> response(Page<T> page) {
        return PageResponse.<T>builder()
                .records(page.getRecords())
                .total(page.getTotal())
                .size(page.getSize())
                .current(page.getCurrent())
                .pages(page.getPages())
                .build();
    }
}

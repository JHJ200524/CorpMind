package org.nageoffer.corpmind.chatbff.application.support;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.nageoffer.corpmind.convention.page.PageResponse;

/**
 * 分页辅助：将接口层页码/页大小规范化为 MyBatis-Plus {@link Page}，并映射为统一 {@link PageResponse}。
 */
public final class PageSupport {

    private PageSupport() {
    }

    /**
     * 方法职责：将调用方传入的分页参数裁剪为安全范围并构造 MyBatis-Plus 分页对象。
     * <p><b>执行链路：</b>若当前页或页大小非法则用默认值（第 1 页、每页 20、最大 100）覆盖 → 调用 {@link Page#of}。</p>
     * <p><b>异常兜底：</b>无；数值裁剪在方法内完成。</p>
     * <p><b>返回含义：</b>用于后续 Mapper {@code selectPage} 的 {@link Page} 实例。</p>
     */
    public static <T> Page<T> page(long current, long size) {
        long safeCurrent = current <= 0 ? 1 : current;
        long safeSize = size <= 0 ? 20 : Math.min(size, 100);
        return Page.of(safeCurrent, safeSize);
    }

    /**
     * 方法职责：将 MyBatis-Plus 分页查询结果转换为对前端约定的 {@link PageResponse} DTO。
     * <p><b>执行链路：</b>从 {@link Page} 读取记录列表、当前页、页大小、总条数、总页数 → {@link PageResponse} 建造者填充。</p>
     * <p><b>异常兜底：</b>无；假定 {@code page} 已由 Mapper 正确填充。</p>
     * <p><b>返回含义：</b>包含当前页数据与分页元信息的统一分页响应体。</p>
     */
    public static <T> PageResponse<T> response(Page<T> page) {
        return PageResponse.<T>builder()
                .records(page.getRecords())
                .current(page.getCurrent())
                .size(page.getSize())
                .total(page.getTotal())
                .pages(page.getPages())
                .build();
    }
}

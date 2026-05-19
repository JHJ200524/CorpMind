package org.nageoffer.corpmind.observability;

import com.alibaba.ttl.TransmittableThreadLocal;

/**
 * 请求元数据线程持有者（可传递到子线程/线程池）。
 */
public final class RequestMetadataHolder {

    private static final ThreadLocal<RequestMetadataSnapshot> HOLDER = new TransmittableThreadLocal<>();

    private RequestMetadataHolder() {
    }

    public static void set(RequestMetadataSnapshot snapshot) {
        HOLDER.set(snapshot);
    }

    public static RequestMetadataSnapshot get() {
        return HOLDER.get();
    }

    public static void clear() {
        HOLDER.remove();
    }
}

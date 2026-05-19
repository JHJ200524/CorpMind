package org.nageoffer.corpmind.observability;

/**
 * 单次请求的元数据快照，存入 {@link RequestMetadataHolder}。
 *
 * @param requestId 链路/请求 ID
 * @param domainId  租户 ID
 * @param userId    用户 ID
 * @param service   服务或 servlet 路径标识
 * @param route     完整路由或 URI
 */
public record RequestMetadataSnapshot(
        String requestId,
        String domainId,
        String userId,
        String service,
        String route
) {
}

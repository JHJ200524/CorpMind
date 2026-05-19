package org.nageoffer.corpmind.observability;

/**
 * 链路追踪与 MDC 键名常量。
 */
public final class TraceConstants {

    /** 响应/请求关联 ID 头。 */
    public static final String HEADER_X_REQUEST_ID = "X-Request-ID";

    /** MDC：链路 ID。 */
    public static final String MDC_TRACE_ID = "traceId";

    /** MDC：租户 ID。 */
    public static final String MDC_DOMAIN_ID = "domainId";

    /** MDC：用户 ID。 */
    public static final String MDC_USER_ID = "userId";

    /** MDC：服务名或路由标识。 */
    public static final String MDC_SERVICE = "service";

    /** MDC：HTTP 路由路径。 */
    public static final String MDC_ROUTE = "route";

    private TraceConstants() {
    }
}

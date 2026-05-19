package org.nageoffer.corpmind.outbox.core;

/**
 * 出站事件投递状态。
 */
public enum OutboxStatus {

    /** 待投递。 */
    PENDING,

    /** 已成功发布到消息系统。 */
    PUBLISHED,

    /** 投递失败，等待重试。 */
    FAILED
}

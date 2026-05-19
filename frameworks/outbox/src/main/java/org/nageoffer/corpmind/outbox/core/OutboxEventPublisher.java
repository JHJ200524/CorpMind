package org.nageoffer.corpmind.outbox.core;

/**
 * 事务内写出站事件的发布器契约（与业务库同事务提交）。
 */
public interface OutboxEventPublisher {

    /**
     * 持久化一条 PENDING 出站事件。
     *
     * @param message 消息描述
     * @return 插入后的主键
     */
    Long publish(OutboxMessage message);
}

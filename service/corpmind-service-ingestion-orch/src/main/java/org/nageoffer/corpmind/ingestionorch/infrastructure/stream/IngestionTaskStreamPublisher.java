package org.nageoffer.corpmind.ingestionorch.infrastructure.stream;

/**
 * 入库任务消息发布端口：由编排服务在事务提交后调用，与具体中间件解耦。
 */
public interface IngestionTaskStreamPublisher {

    /**
     * 将一条任务消息追加到流（如 Redis Stream）。
     *
     * @param message 不可变消息快照
     */
    void publish(IngestionTaskMessage message);
}

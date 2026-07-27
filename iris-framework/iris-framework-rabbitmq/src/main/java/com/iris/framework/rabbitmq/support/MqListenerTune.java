package com.iris.framework.rabbitmq.support;

import lombok.Data;

/**
 * 单个 MQ 消费组的并发/预取调参，用于隔离不同业务容器。
 */
@Data
public class MqListenerTune {
    /** 初始消费者数 */
    private int concurrency = 1;
    /** 最大消费者数 */
    private int maxConcurrency = 1;
    /** 每个消费者预取；长耗时任务建议 1 */
    private int prefetch = 1;
    private boolean defaultRequeueRejected = false;
}
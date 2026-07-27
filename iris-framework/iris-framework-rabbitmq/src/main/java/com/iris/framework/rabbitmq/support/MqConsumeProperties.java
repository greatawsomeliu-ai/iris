package com.iris.framework.rabbitmq.support;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@Data
@ConfigurationProperties(prefix = "iris.rabbitmq.consume")
public class MqConsumeProperties {
    /** 失败后最多处理次数（含首次）；用尽后 reject 进死信 */
    private int maxAttempts = 3;
    /** 成功幂等标记 TTL */
    private Duration doneTtl = Duration.ofDays(7);
    /** 处理锁 TTL（应大于单次消费最坏耗时） */
    private Duration lockTtl = Duration.ofMinutes(30);
}
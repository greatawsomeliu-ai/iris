package com.iris.msg.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "iris.rabbitmq.notify")
public class NotifyRabbitMqProperties {
    private String exchange = "iris.topic.exchange";
    private String emailRoutingKey = "notify.email";
    /** v2：带 DLX 参数的新队列；旧 iris.notify.email.queue 可在确认无积压后删除 */
    private String emailQueue = "iris.notify.email.queue.v2";
}
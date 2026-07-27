package com.iris.document.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "iris.rabbitmq.document")
@Data
public class RabbitMqProperties {
    private String exchange;
    private String routingKey;
    /** 案例向量索引 routing key，默认 document.case.index */
    private String caseIndexRoutingKey;
}

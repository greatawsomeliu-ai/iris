package com.iris.review.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "iris.rabbitmq.ticket")
@Data
public class TicketRabbitMqProperties {
    private String exchange;
    private String routingKey;
}
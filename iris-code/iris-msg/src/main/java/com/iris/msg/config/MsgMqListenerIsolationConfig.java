package com.iris.msg.config;

import com.iris.framework.rabbitmq.support.MqListenerFactoryNames;
import com.iris.framework.rabbitmq.support.MqListenerFactorySupport;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.boot.autoconfigure.amqp.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 邮件通知与 DLQ 使用独立消费容器，避免与其它业务争抢（本服务内主要隔离邮件吞吐与死信）。
 */
@Configuration
@EnableConfigurationProperties(MsgMqListenerProperties.class)
@RequiredArgsConstructor
public class MsgMqListenerIsolationConfig {
    private final MsgMqListenerProperties properties;
    private final SimpleRabbitListenerContainerFactoryConfigurer configurer;
    private final ConnectionFactory connectionFactory;

    @Bean(name = MqListenerFactoryNames.NOTIFY_EMAIL)
    public SimpleRabbitListenerContainerFactory notifyEmailListenerFactory() {
        return MqListenerFactorySupport.create(
                configurer, connectionFactory,
                MqListenerFactoryNames.NOTIFY_EMAIL,
                properties.getNotifyEmail());
    }

    @Bean(name = MqListenerFactoryNames.DLQ)
    public SimpleRabbitListenerContainerFactory dlqListenerFactory() {
        return MqListenerFactorySupport.create(
                configurer, connectionFactory,
                MqListenerFactoryNames.DLQ,
                properties.getDlq());
    }
}
package com.iris.agent.config;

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
 * Agent 侧按业务隔离消费容器：文档 AI / 工单 AI / 案例索引 / DLQ 互不影响并发与预取。
 */
@Configuration
@EnableConfigurationProperties(AgentMqListenerProperties.class)
@RequiredArgsConstructor
public class AgentMqListenerIsolationConfig {
    private final AgentMqListenerProperties properties;
    private final SimpleRabbitListenerContainerFactoryConfigurer configurer;
    private final ConnectionFactory connectionFactory;

    @Bean(name = MqListenerFactoryNames.DOCUMENT_REVIEW)
    public SimpleRabbitListenerContainerFactory documentReviewListenerFactory() {
        return MqListenerFactorySupport.create(
                configurer, connectionFactory,
                MqListenerFactoryNames.DOCUMENT_REVIEW,
                properties.getDocumentReview());
    }

    @Bean(name = MqListenerFactoryNames.TICKET_REVIEW)
    public SimpleRabbitListenerContainerFactory ticketReviewListenerFactory() {
        return MqListenerFactorySupport.create(
                configurer, connectionFactory,
                MqListenerFactoryNames.TICKET_REVIEW,
                properties.getTicketReview());
    }

    @Bean(name = MqListenerFactoryNames.DOCUMENT_CASE_INDEX)
    public SimpleRabbitListenerContainerFactory documentCaseIndexListenerFactory() {
        return MqListenerFactorySupport.create(
                configurer, connectionFactory,
                MqListenerFactoryNames.DOCUMENT_CASE_INDEX,
                properties.getDocumentCaseIndex());
    }

    @Bean(name = MqListenerFactoryNames.DLQ)
    public SimpleRabbitListenerContainerFactory dlqListenerFactory() {
        return MqListenerFactorySupport.create(
                configurer, connectionFactory,
                MqListenerFactoryNames.DLQ,
                properties.getDlq());
    }
}
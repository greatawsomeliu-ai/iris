package com.iris.framework.rabbitmq.config;

import com.iris.framework.cache.config.IrisCacheAutoConfiguration;
import com.iris.framework.cache.helper.CacheHelper;
import com.iris.framework.rabbitmq.client.RabbitClient;
import com.iris.framework.rabbitmq.support.MqConsumeProperties;
import com.iris.framework.rabbitmq.support.MqDeadLetterConstants;
import com.iris.framework.rabbitmq.support.MqReliableConsumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

@AutoConfiguration(after = IrisCacheAutoConfiguration.class)
@EnableConfigurationProperties(MqConsumeProperties.class)
@Slf4j
public class RabbitMqAutoConfig {
    @Bean
    @ConditionalOnMissingBean
    public RabbitClient rabbitClient(RabbitTemplate rabbitTemplate) {
        log.info("RabbitClient init");
        return new RabbitClient(rabbitTemplate);
    }

    @Bean
    @ConditionalOnMissingBean(name = "irisDlxExchange")
    public TopicExchange irisDlxExchange() {
        log.info("declare iris DLX exchange={}", MqDeadLetterConstants.DLX_EXCHANGE);
        return new TopicExchange(MqDeadLetterConstants.DLX_EXCHANGE, true, false);
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(CacheHelper.class)
    public MqReliableConsumer mqReliableConsumer(CacheHelper cacheHelper,
                                                 RabbitClient rabbitClient,
                                                 MqConsumeProperties properties) {
        log.info("MqReliableConsumer init, maxAttempts={}", properties.getMaxAttempts());
        return new MqReliableConsumer(cacheHelper, rabbitClient, properties);
    }
}
package com.iris.framework.rabbitmq.support;

import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.boot.autoconfigure.amqp.SimpleRabbitListenerContainerFactoryConfigurer;

/**
 * 基于 Boot 默认配置再叠加业务调参，创建独立 ListenerContainerFactory。
 */
@Slf4j
public final class MqListenerFactorySupport {
    private MqListenerFactorySupport() {
    }

    public static SimpleRabbitListenerContainerFactory create(
            SimpleRabbitListenerContainerFactoryConfigurer configurer,
            ConnectionFactory connectionFactory,
            String factoryName,
            MqListenerTune tune) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        configurer.configure(factory, connectionFactory);
        MqListenerTune t = tune == null ? new MqListenerTune() : tune;
        int concurrency = Math.max(1, t.getConcurrency());
        int maxConcurrency = Math.max(concurrency, t.getMaxConcurrency());
        int prefetch = Math.max(1, t.getPrefetch());
        factory.setConcurrentConsumers(concurrency);
        factory.setMaxConcurrentConsumers(maxConcurrency);
        factory.setPrefetchCount(prefetch);
        factory.setDefaultRequeueRejected(t.isDefaultRequeueRejected());
        log.info("mq listener factory ready, name={}, concurrency={}-{}, prefetch={}, requeueRejected={}",
                factoryName, concurrency, maxConcurrency, prefetch, t.isDefaultRequeueRejected());
        return factory;
    }
}
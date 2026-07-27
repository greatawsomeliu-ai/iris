package com.iris.msg.listener;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.json.JSONUtil;
import com.iris.api.msg.mq.NotifyMqMessage;
import com.iris.framework.rabbitmq.support.MqDeadLetterConstants;
import com.iris.framework.rabbitmq.support.MqListenerFactoryNames;
import com.iris.framework.rabbitmq.support.MqReliableConsumer;
import com.iris.msg.service.NotifyDispatchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.ExchangeTypes;
import org.springframework.amqp.rabbit.annotation.Argument;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
@Slf4j
@RequiredArgsConstructor
public class NotifyEmailMessageListener {
    private final NotifyDispatchService notifyDispatchService;
    private final MqReliableConsumer mqReliableConsumer;

    @Value("${iris.rabbitmq.notify.exchange}")
    private String exchange;

    @Value("${iris.rabbitmq.notify.email-routing-key}")
    private String routingKey;

    @RabbitListener(
            containerFactory = MqListenerFactoryNames.NOTIFY_EMAIL,
            bindings = @QueueBinding(
            value = @Queue(
                    value = "${iris.rabbitmq.notify.email-queue}",
                    durable = "true",
                    arguments = {
                            @Argument(name = "x-dead-letter-exchange", value = MqDeadLetterConstants.DLX_EXCHANGE),
                            @Argument(name = "x-dead-letter-routing-key", value = MqDeadLetterConstants.NOTIFY_EMAIL_DLQ_RK)
                    }
            ),
            exchange = @Exchange(value = "${iris.rabbitmq.notify.exchange}", type = ExchangeTypes.TOPIC),
            key = "${iris.rabbitmq.notify.email-routing-key}"
    ))
    public void listen(String body) {
        NotifyMqMessage message = JSONUtil.toBean(body, NotifyMqMessage.class);
        log.info("received notify email mq, scene={}, userId={}, bizNo={}",
                message == null ? null : message.getScene(),
                message == null ? null : message.getUserId(),
                message == null ? null : message.getBizNo());
        if (ObjectUtil.isEmpty(message) || !StringUtils.hasText(message.getChannel())) {
            log.warn("ignore invalid notify mq body={}", body);
            return;
        }
        String bizKey = "notify:"
                + safe(message.getChannel()) + ":"
                + safe(message.getScene()) + ":"
                + safe(message.getBizNo()) + ":"
                + (message.getUserId() == null ? "0" : message.getUserId());
        mqReliableConsumer.consume(
                bizKey,
                exchange,
                routingKey,
                message,
                () -> notifyDispatchService.dispatch(message));
    }

    private static String safe(String v) {
        return StringUtils.hasText(v) ? v.trim() : "_";
    }
}
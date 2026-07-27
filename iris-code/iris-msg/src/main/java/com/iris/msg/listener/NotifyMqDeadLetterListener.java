package com.iris.msg.listener;

import com.iris.framework.rabbitmq.support.MqDeadLetterConstants;
import com.iris.framework.rabbitmq.support.MqListenerFactoryNames;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.ExchangeTypes;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class NotifyMqDeadLetterListener {

    @RabbitListener(
            containerFactory = MqListenerFactoryNames.DLQ,
            bindings = @QueueBinding(
                    value = @Queue(value = MqDeadLetterConstants.NOTIFY_EMAIL_DLQ, durable = "true"),
                    exchange = @Exchange(value = MqDeadLetterConstants.DLX_EXCHANGE, type = ExchangeTypes.TOPIC),
                    key = MqDeadLetterConstants.NOTIFY_EMAIL_DLQ_RK
            ))
    public void onNotifyEmailDlq(String body) {
        log.error("[DLQ] notify.email body={}", body);
    }
}
package com.iris.agent.listener;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.json.JSONUtil;
import com.iris.agent.service.TicketReviewService;
import com.iris.api.review.mq.TicketReviewMqMessage;
import com.iris.framework.rabbitmq.support.MqDeadLetterConstants;
import com.iris.framework.rabbitmq.support.MqListenerFactoryNames;
import com.iris.framework.rabbitmq.support.MqReliableConsumer;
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

@Component
@Slf4j
@RequiredArgsConstructor
public class TicketReviewMessageListener {

    private final TicketReviewService ticketReviewService;
    private final MqReliableConsumer mqReliableConsumer;

    @Value("${iris.rabbitmq.ticket.exchange}")
    private String exchange;

    @Value("${iris.rabbitmq.ticket.routing-key}")
    private String routingKey;

    @RabbitListener(
            containerFactory = MqListenerFactoryNames.TICKET_REVIEW,
            bindings = @QueueBinding(
            value = @Queue(
                    value = "${iris.rabbitmq.ticket.queue}",
                    durable = "true",
                    arguments = {
                            @Argument(name = "x-dead-letter-exchange", value = MqDeadLetterConstants.DLX_EXCHANGE),
                            @Argument(name = "x-dead-letter-routing-key", value = MqDeadLetterConstants.TICKET_REVIEW_DLQ_RK)
                    }
            ),
            exchange = @Exchange(value = "${iris.rabbitmq.ticket.exchange}", type = ExchangeTypes.TOPIC),
            key = "${iris.rabbitmq.ticket.routing-key}"
    ))
    public void listen(String body) {
        TicketReviewMqMessage message = JSONUtil.toBean(body, TicketReviewMqMessage.class);
        log.info("received ticket review mq, ticketId={}, reviewId={}, fileCount={}",
                message == null ? null : message.getTicketId(),
                message == null ? null : message.getReviewId(),
                message == null || message.getFileIds() == null ? 0 : message.getFileIds().size());
        if (ObjectUtil.isEmpty(message) || message.getReviewId() == null) {
            log.warn("ignore invalid ticket review mq body={}", body);
            return;
        }
        mqReliableConsumer.consume(
                "ticket-review:" + message.getReviewId(),
                exchange,
                routingKey,
                message,
                () -> ticketReviewService.reviewAndComplete(message));
    }
}
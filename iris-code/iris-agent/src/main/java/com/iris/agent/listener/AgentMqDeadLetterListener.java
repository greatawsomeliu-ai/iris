package com.iris.agent.listener;

import com.iris.framework.rabbitmq.support.MqDeadLetterConstants;
import com.iris.framework.rabbitmq.support.MqListenerFactoryNames;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.ExchangeTypes;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * 业务队列死信落盘日志，便于排查用尽重试后的消息。
 */
@Component
@Slf4j
public class AgentMqDeadLetterListener {

    @RabbitListener(
            containerFactory = MqListenerFactoryNames.DLQ,
            bindings = @QueueBinding(
                    value = @Queue(value = MqDeadLetterConstants.DOCUMENT_REVIEW_DLQ, durable = "true"),
                    exchange = @Exchange(value = MqDeadLetterConstants.DLX_EXCHANGE, type = ExchangeTypes.TOPIC),
                    key = MqDeadLetterConstants.DOCUMENT_REVIEW_DLQ_RK
            ))
    public void onDocumentReviewDlq(String body) {
        log.error("[DLQ] document.review body={}", body);
    }

    @RabbitListener(
            containerFactory = MqListenerFactoryNames.DLQ,
            bindings = @QueueBinding(
                    value = @Queue(value = MqDeadLetterConstants.TICKET_REVIEW_DLQ, durable = "true"),
                    exchange = @Exchange(value = MqDeadLetterConstants.DLX_EXCHANGE, type = ExchangeTypes.TOPIC),
                    key = MqDeadLetterConstants.TICKET_REVIEW_DLQ_RK
            ))
    public void onTicketReviewDlq(String body) {
        log.error("[DLQ] ticket.review body={}", body);
    }

    @RabbitListener(
            containerFactory = MqListenerFactoryNames.DLQ,
            bindings = @QueueBinding(
                    value = @Queue(value = MqDeadLetterConstants.DOCUMENT_CASE_INDEX_DLQ, durable = "true"),
                    exchange = @Exchange(value = MqDeadLetterConstants.DLX_EXCHANGE, type = ExchangeTypes.TOPIC),
                    key = MqDeadLetterConstants.DOCUMENT_CASE_INDEX_DLQ_RK
            ))
    public void onDocumentCaseIndexDlq(String body) {
        log.error("[DLQ] document.case.index body={}", body);
    }
}
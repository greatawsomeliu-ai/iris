package com.iris.agent.listener;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.json.JSONUtil;
import com.iris.agent.service.DocumentReviewService;
import com.iris.api.document.mq.DocumentReviewMqMessage;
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
public class DocumentMassageListener {

    private final DocumentReviewService documentReviewService;
    private final MqReliableConsumer mqReliableConsumer;

    @Value("${iris.rabbitmq.document.exchange}")
    private String exchange;

    @Value("${iris.rabbitmq.document.routing-key}")
    private String routingKey;

    @RabbitListener(
            containerFactory = MqListenerFactoryNames.DOCUMENT_REVIEW,
            bindings = @QueueBinding(
            value = @Queue(
                    value = "${iris.rabbitmq.document.queue}",
                    durable = "true",
                    arguments = {
                            @Argument(name = "x-dead-letter-exchange", value = MqDeadLetterConstants.DLX_EXCHANGE),
                            @Argument(name = "x-dead-letter-routing-key", value = MqDeadLetterConstants.DOCUMENT_REVIEW_DLQ_RK)
                    }
            ),
            exchange = @Exchange(value = "${iris.rabbitmq.document.exchange}", type = ExchangeTypes.TOPIC),
            key = "${iris.rabbitmq.document.routing-key}"
    ))
    public void listen(String body) {
        DocumentReviewMqMessage message = JSONUtil.toBean(body, DocumentReviewMqMessage.class);
        log.info("received document review mq, documentId={}, fileId={}, reviewId={}",
                message == null ? null : message.getDocumentId(),
                message == null ? null : message.getFileId(),
                message == null ? null : message.getReviewId());
        if (ObjectUtil.isEmpty(message) || message.getReviewId() == null) {
            log.warn("ignore invalid document review mq body={}", body);
            return;
        }
        mqReliableConsumer.consume(
                "doc-review:" + message.getReviewId(),
                exchange,
                routingKey,
                message,
                () -> documentReviewService.reviewAndComplete(message));
    }
}
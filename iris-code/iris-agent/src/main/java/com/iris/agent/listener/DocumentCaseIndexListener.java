package com.iris.agent.listener;

import cn.hutool.core.util.ObjectUtil;
import cn.hutool.json.JSONUtil;
import com.iris.agent.rag.DocumentCaseIndexer;
import com.iris.api.document.mq.DocumentCaseIndexMqMessage;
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

import java.time.Duration;

@Component
@Slf4j
@RequiredArgsConstructor
public class DocumentCaseIndexListener {

    private final DocumentCaseIndexer documentCaseIndexer;
    private final MqReliableConsumer mqReliableConsumer;

    @Value("${iris.rabbitmq.document.exchange}")
    private String exchange;

    @Value("${iris.rabbitmq.document.case-index-routing-key:document.case.index}")
    private String routingKey;

    @RabbitListener(
            containerFactory = MqListenerFactoryNames.DOCUMENT_CASE_INDEX,
            bindings = @QueueBinding(
            value = @Queue(
                    value = "${iris.rabbitmq.document.case-index-queue:iris.document.case.index.queue.v2}",
                    durable = "true",
                    arguments = {
                            @Argument(name = "x-dead-letter-exchange", value = MqDeadLetterConstants.DLX_EXCHANGE),
                            @Argument(name = "x-dead-letter-routing-key", value = MqDeadLetterConstants.DOCUMENT_CASE_INDEX_DLQ_RK)
                    }
            ),
            exchange = @Exchange(value = "${iris.rabbitmq.document.exchange}", type = ExchangeTypes.TOPIC),
            key = "${iris.rabbitmq.document.case-index-routing-key:document.case.index}"
    ))
    public void listen(String body) {
        DocumentCaseIndexMqMessage message = JSONUtil.toBean(body, DocumentCaseIndexMqMessage.class);
        log.info("received document case index mq, documentId={}, fileId={}",
                message == null ? null : message.getDocumentId(),
                message == null ? null : message.getFileId());
        if (ObjectUtil.isEmpty(message) || message.getDocumentId() == null || message.getFileId() == null) {
            log.warn("ignore invalid document case index mq body={}", body);
            return;
        }
        // 短幂等窗口：吸收重投重复；允许稍后重新归档再索引
        mqReliableConsumer.consume(
                "doc-case:" + message.getDocumentId() + ":" + message.getFileId(),
                Duration.ofHours(2),
                0,
                exchange,
                routingKey,
                message,
                () -> documentCaseIndexer.index(message));
    }
}
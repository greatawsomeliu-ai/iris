package com.iris.document.support;

import com.iris.api.document.mq.DocumentCaseIndexMqMessage;
import com.iris.document.constants.RoutingKey;
import com.iris.document.domain.entity.DocDocument;
import com.iris.document.properties.RabbitMqProperties;
import com.iris.framework.rabbitmq.client.RabbitClient;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

/**
 * 文档归档后 afterCommit 投递案例索引 MQ。
 */
@Component
@RequiredArgsConstructor
public class DocumentCaseIndexPublisher {
    private final RabbitClient rabbitClient;
    private final RabbitMqProperties rabbitMqProperties;

    public void publishAfterCommit(DocDocument document) {
        if (document == null || document.getId() == null || document.getFileId() == null) {
            return;
        }
        DocumentCaseIndexMqMessage message = new DocumentCaseIndexMqMessage();
        message.setDocumentId(document.getId());
        message.setFileId(document.getFileId());
        message.setTitle(document.getTitle());
        message.setDocType(document.getDocType());
        message.setOwnerId(document.getOwnerId());
        message.setOwnerName(document.getOwnerName());

        String routingKey = StringUtils.hasText(rabbitMqProperties.getCaseIndexRoutingKey())
                ? rabbitMqProperties.getCaseIndexRoutingKey().trim()
                : RoutingKey.DOCUMENT_CASE_INDEX_ROUTING_KEY;
        Runnable send = () -> rabbitClient.sendMsg(
                rabbitMqProperties.getExchange(),
                routingKey,
                message);

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send.run();
                }
            });
        } else {
            send.run();
        }
    }
}

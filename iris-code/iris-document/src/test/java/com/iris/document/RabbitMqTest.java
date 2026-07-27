package com.iris.document;

import com.iris.api.document.mq.DocumentReviewMqMessage;
import com.iris.document.properties.RabbitMqProperties;
import com.iris.framework.rabbitmq.client.RabbitClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.util.StringUtils;

@SpringBootTest
public class RabbitMqTest {
    @Autowired
    private RabbitClient rabbitClient;

    @Autowired
    private RabbitMqProperties rabbitMqProperties;

    @Test
    public void testRabbitClient() {
        DocumentReviewMqMessage message = new DocumentReviewMqMessage();
        message.setDocumentId(1L);
        message.setFileId(1L);
        message.setReviewId(1L);
        String routingKey = StringUtils.hasText(rabbitMqProperties.getRoutingKey())
                ? rabbitMqProperties.getRoutingKey()
                : com.iris.document.constants.RoutingKey.DOCUMENT_REVIEW_ROUTING_KEY;
        rabbitClient.sendMsg(rabbitMqProperties.getExchange(), routingKey, message);
    }
}

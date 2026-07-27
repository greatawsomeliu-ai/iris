package com.iris.framework.rabbitmq.client;

import cn.hutool.core.util.CharsetUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import java.util.Optional;

/**
 * 消息处理类
 *
 * @author zzj
 * @version 1.0
 */
@Slf4j
@RequiredArgsConstructor
public class RabbitClient {

    private final RabbitTemplate rabbitTemplate;

    public void sendMsg(String exchange, String routingKey, Object msg) {
       this.sendMsg(exchange, routingKey, msg, null, null);
    }
//    @Retryable(value = MqException.class, maxAttempts = 3, backoff = @Backoff(value = 3000, multiplier = 1.5), recover = "saveFailMag")
    public void sendMsg(String exchange, String routingKey, Object msg, Long delay, Long msgId) {

        String jsonMsg = JSONUtil.toJsonStr(msg);
        Long msgIdOptional = Optional.ofNullable(msgId).orElseGet(IdUtil::getSnowflakeNextId);

        Long delayTime = Optional.ofNullable(delay).orElse(-1L);

        log.info("消息发送！exchange = {}, routingKey = {}, msg = {}, msgId = {}", exchange, routingKey, jsonMsg, msgId);



        Message message = MessageBuilder.withBody(StrUtil.bytes(jsonMsg, CharsetUtil.CHARSET_UTF_8))
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .setMessageId(msgIdOptional.toString())
                .build();

        try {
//            this.rabbitTemplate.convertAndSend(exchange, routingKey, message, new DelayMessagePostProcessor(delayTime), correlationData);
            this.rabbitTemplate.convertAndSend(exchange, routingKey,
                message,(massage) ->{
                    message.getMessageProperties().setDelayLong(delayTime);
                    return message;}
                    , new CorrelationData(msgIdOptional.toString()));
        } catch (Exception e) {
            log.error("send error:{}", String.valueOf(e));
            throw new IllegalStateException("mq send failed, exchange=" + exchange + ", routingKey=" + routingKey, e);
        }
    }
}

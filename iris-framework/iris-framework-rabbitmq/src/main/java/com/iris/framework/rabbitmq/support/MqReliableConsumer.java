package com.iris.framework.rabbitmq.support;

import com.iris.framework.cache.constant.RedisKeyConstants;
import com.iris.framework.cache.helper.CacheHelper;
import com.iris.framework.rabbitmq.client.RabbitClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.util.StringUtils;

import java.time.Duration;

/**
 * MQ 可靠消费：Redis 幂等 + 有限次重投 + 用尽后 reject 进 DLX。
 * <p>
 * 依赖 listener {@code default-requeue-rejected=false}：用尽后抛
 * {@link AmqpRejectAndDontRequeueException} 才会路由到队列配置的死信交换机。
 */
@Slf4j
@RequiredArgsConstructor
public class MqReliableConsumer {
    private final CacheHelper cacheHelper;
    private final RabbitClient rabbitClient;
    private final MqConsumeProperties properties;

    public void consume(String bizKey,
                        String exchange,
                        String routingKey,
                        Object republishPayload,
                        Runnable handler) {
        consume(bizKey, properties.getDoneTtl(), properties.getMaxAttempts(),
                exchange, routingKey, republishPayload, handler);
    }

    public void consume(String bizKey,
                        Duration doneTtl,
                        int maxAttempts,
                        String exchange,
                        String routingKey,
                        Object republishPayload,
                        Runnable handler) {
        if (!StringUtils.hasText(bizKey)) {
            throw new PermanentMqException("mq bizKey empty");
        }
        String doneKey = String.format(RedisKeyConstants.MQ_DONE, bizKey);
        if (Boolean.TRUE.equals(cacheHelper.hasKey(doneKey))) {
            log.info("mq idempotent skip, key={}", bizKey);
            return;
        }

        String lockKey = String.format(RedisKeyConstants.MQ_LOCK, bizKey);
        Duration lockTtl = properties.getLockTtl() == null
                ? RedisKeyConstants.MQ_LOCK_TTL
                : properties.getLockTtl();
        Boolean locked = cacheHelper.setIfAbsent(lockKey, "1", lockTtl);
        if (!Boolean.TRUE.equals(locked)) {
            log.info("mq concurrent skip (lock held), key={}", bizKey);
            return;
        }

        try {
            if (Boolean.TRUE.equals(cacheHelper.hasKey(doneKey))) {
                log.info("mq idempotent skip after lock, key={}", bizKey);
                return;
            }
            handler.run();
            Duration ttl = doneTtl == null ? RedisKeyConstants.MQ_DONE_TTL : doneTtl;
            cacheHelper.set(doneKey, "1", ttl);
            cacheHelper.delete(String.format(RedisKeyConstants.MQ_RETRY, bizKey));
            log.info("mq consume ok, key={}", bizKey);
        } catch (PermanentMqException ex) {
            log.warn("mq permanent fail, ack without retry, key={}, reason={}", bizKey, ex.getMessage());
            Duration ttl = doneTtl == null ? RedisKeyConstants.MQ_DONE_TTL : doneTtl;
            cacheHelper.set(doneKey, "1", ttl);
        } catch (Exception ex) {
            long attempt = incrementRetry(bizKey);
            int max = maxAttempts <= 0 ? properties.getMaxAttempts() : maxAttempts;
            if (attempt < max
                    && StringUtils.hasText(exchange)
                    && StringUtils.hasText(routingKey)
                    && republishPayload != null) {
                log.warn("mq retry {}/{}, key={}, err={}", attempt, max, bizKey, ex.toString());
                rabbitClient.sendMsg(exchange, routingKey, republishPayload);
                return;
            }
            log.error("mq exhausted -> DLQ, attempts={}/{}, key={}", attempt, max, bizKey, ex);
            throw new AmqpRejectAndDontRequeueException("mq exhausted: " + bizKey, ex);
        } finally {
            cacheHelper.delete(lockKey);
        }
    }

    private long incrementRetry(String bizKey) {
        String retryKey = String.format(RedisKeyConstants.MQ_RETRY, bizKey);
        Long n = cacheHelper.increment(retryKey);
        cacheHelper.expire(retryKey, RedisKeyConstants.MQ_RETRY_TTL);
        return n == null ? 1L : n;
    }
}
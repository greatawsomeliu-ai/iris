package com.iris.framework.cache.constant;

import java.time.Duration;

public final class RedisKeyConstants {
    public static final String AUTH_REFRESH = CacheKeyPrefix.AUTH + ":refresh:%s";
    public static final String AUTH_SESSION = CacheKeyPrefix.AUTH + ":session:%s";
    public static final String AUTH_PERMISSION = CacheKeyPrefix.AUTH + ":perm:%s";
    public static final String AUTH_BLACKLIST = CacheKeyPrefix.BLACKLIST + ":%s";
    public static final String AUTH_CAPTCHA = CacheKeyPrefix.AUTH + ":captcha:%s";
    public static final Duration AUTH_BLACKLIST_TTL = Duration.ofHours(2);
    public static final Duration AUTH_CAPTCHA_TTL = Duration.ofMinutes(5);

    /** MQ 消费成功幂等标记：iris:mq:done:{bizKey} */
    public static final String MQ_DONE = "iris:mq:done:%s";
    /** MQ 消费处理锁：iris:mq:lock:{bizKey} */
    public static final String MQ_LOCK = "iris:mq:lock:%s";
    /** MQ 失败重试计数：iris:mq:retry:{bizKey} */
    public static final String MQ_RETRY = "iris:mq:retry:%s";
    public static final Duration MQ_DONE_TTL = Duration.ofDays(7);
    public static final Duration MQ_LOCK_TTL = Duration.ofMinutes(30);
    public static final Duration MQ_RETRY_TTL = Duration.ofDays(1);

    private RedisKeyConstants() {
    }
}
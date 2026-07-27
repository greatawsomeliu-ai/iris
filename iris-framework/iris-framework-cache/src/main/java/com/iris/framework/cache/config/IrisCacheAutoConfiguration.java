package com.iris.framework.cache.config;

import com.iris.framework.cache.helper.CacheHelper;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * 缓存自动配置。底层 Redis 客户端由 Redisson Spring Boot Starter 提供，
 * 仍复用 Spring Data Redis 的 {@link StringRedisTemplate}。
 */
@AutoConfiguration
@AutoConfigureAfter(RedisAutoConfiguration.class)
public class IrisCacheAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public RedisProperties redisProperties() {
        return new RedisProperties();
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(StringRedisTemplate.class)
    public CacheHelper cacheHelper(StringRedisTemplate stringRedisTemplate) {
        return new CacheHelper(stringRedisTemplate);
    }
}

package com.iris.framework.cache.config;

import lombok.Data;

@Data
public class RedisProperties {
    private String keyPrefix = "iris";
}

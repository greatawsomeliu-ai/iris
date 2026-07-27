package com.iris.framework.cache.model;

import java.time.Duration;

public class RedisKey {
    private final String prefix;
    private final String suffix;
    private final Duration ttl;

    public RedisKey(String prefix, String suffix, Duration ttl) {
        this.prefix = prefix;
        this.suffix = suffix;
        this.ttl = ttl;
    }

    public String getPrefix() {
        return prefix;
    }

    public String getSuffix() {
        return suffix;
    }

    public Duration getTtl() {
        return ttl;
    }

    public String getRealKey(String key) {
        return prefix + ":" + suffix + ":" + key;
    }
}

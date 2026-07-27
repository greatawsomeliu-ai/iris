package com.iris.framework.security.jwt;

import java.time.Duration;

public class JwtProperties {
    private String secret = "iris-default-secret-key-please-change";
    private Duration expire = Duration.ofHours(2);
    private String headerName = "Authorization";

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public Duration getExpire() {
        return expire;
    }

    public void setExpire(Duration expire) {
        this.expire = expire;
    }

    public String getHeaderName() {
        return headerName;
    }

    public void setHeaderName(String headerName) {
        this.headerName = headerName;
    }
}

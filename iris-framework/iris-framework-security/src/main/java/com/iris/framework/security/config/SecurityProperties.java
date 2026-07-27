package com.iris.framework.security.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.convert.DurationUnit;

import java.time.Duration;
import java.time.temporal.ChronoUnit;

@Data
@ConfigurationProperties(prefix = "iris.security")
public class SecurityProperties {
    public static final String INTERNAL_TOKEN_HEADER = "X-Internal-Token";

    private String issuer = "iris";
    private String secret = "iris-security-signing-secret-key-please-change";
    private String internalToken = "iris-internal-token-change-me";

    /**
     * access token 有效期，配置值为分钟数，例如 access-token-expire: 30
     */
    @DurationUnit(ChronoUnit.MINUTES)
    private Duration accessTokenExpire;

    /**
     * refresh token 有效期，配置值为天数，例如 refresh-token-expire: 7
     */
    @DurationUnit(ChronoUnit.DAYS)
    private Duration refreshTokenExpire;
}

package com.iris.framework.security.model;

import lombok.Data;

@Data
public class TokenPair {
    private String accessToken;
    private String refreshToken;
    private long expireAt;
}

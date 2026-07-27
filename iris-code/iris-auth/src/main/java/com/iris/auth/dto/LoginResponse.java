package com.iris.auth.dto;

import com.iris.framework.security.model.TokenPair;
import lombok.Data;

@Data
public class LoginResponse {
    private TokenPair tokenPair;
    private Long userId;
    private String username;
}

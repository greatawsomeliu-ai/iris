package com.iris.auth.dto;

import lombok.Data;

@Data
public class RefreshRequest {
    private String refreshToken;
    /** 登出时可放在 body；优先仍读 Authorization header */
    private String accessToken;
}

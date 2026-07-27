package com.iris.api.system.dto;

import lombok.Data;

/**
 * 内部校验登录凭证请求。
 */
@Data
public class VerifyLoginRequest {
    private String username;
    private String password;
}

package com.iris.auth.dto;

import lombok.Data;

@Data
public class RegisterRequest {
    private String username;
    private String password;
    private String email;
    private String nickname;
    private String captchaId;
    private String captchaCode;
}

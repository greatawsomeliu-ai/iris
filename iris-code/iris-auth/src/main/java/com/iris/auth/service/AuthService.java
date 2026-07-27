package com.iris.auth.service;

import com.iris.auth.dto.CaptchaVo;
import com.iris.auth.dto.LoginRequest;
import com.iris.auth.dto.LoginResponse;
import com.iris.auth.dto.RefreshRequest;
import com.iris.auth.dto.RegisterRequest;

public interface AuthService {
    CaptchaVo createCaptcha();

    LoginResponse login(LoginRequest request);

    LoginResponse register(RegisterRequest request);

    LoginResponse refresh(RefreshRequest request);

    void logout(String accessToken, String refreshToken);
}
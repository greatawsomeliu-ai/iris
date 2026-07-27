package com.iris.auth.controller;

import com.github.xiaoymin.knife4j.annotations.ApiSupport;
import com.iris.auth.dto.CaptchaVo;
import com.iris.auth.dto.LoginRequest;
import com.iris.auth.dto.LoginResponse;
import com.iris.auth.dto.RefreshRequest;
import com.iris.auth.dto.RegisterRequest;
import com.iris.auth.service.AuthService;
import com.iris.framework.common.model.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@Tag(name = "认证中心")
@RequiredArgsConstructor
@ApiSupport(author = "IRIS")
public class AuthController {
    private final AuthService authService;

    @GetMapping("/captcha")
    @Operation(summary = "获取图形验证码")
    public Result<CaptchaVo> captcha() {
        return Result.success(authService.createCaptcha());
    }

    @PostMapping("/login")
    @Operation(summary = "登录")
    public Result<LoginResponse> login(@RequestBody LoginRequest request) {
        return Result.success(authService.login(request));
    }

    @PostMapping("/register")
    @Operation(summary = "注册")
    public Result<LoginResponse> register(@RequestBody RegisterRequest request) {
        return Result.success(authService.register(request));
    }

    @PostMapping("/refresh")
    @Operation(summary = "刷新令牌")
    public Result<LoginResponse> refresh(@RequestBody RefreshRequest request) {
        return Result.success(authService.refresh(request));
    }

    @PostMapping("/logout")
    @Operation(summary = "退出登录")
    public Result<Void> logout(@RequestHeader(value = "Authorization", required = false) String authorization,
                               @RequestBody(required = false) RefreshRequest request) {
        String accessToken = authorization != null && authorization.startsWith("Bearer ")
                ? authorization.substring(7)
                : null;
        if ((accessToken == null || accessToken.isBlank()) && request != null) {
            accessToken = request.getAccessToken();
        }
        String refreshToken = request == null ? null : request.getRefreshToken();
        authService.logout(accessToken, refreshToken);
        return Result.success();
    }
}
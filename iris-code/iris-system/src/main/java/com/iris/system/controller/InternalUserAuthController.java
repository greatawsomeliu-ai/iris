package com.iris.system.controller;

import com.github.xiaoymin.knife4j.annotations.ApiSupport;
import com.iris.api.system.dto.RegisterRequest;
import com.iris.api.system.dto.VerifyLoginRequest;
import com.iris.api.system.vo.LoginUserVo;
import com.iris.framework.common.model.Result;
import com.iris.system.service.UserAuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 仅供微服务内部（Feign）调用的认证接口，不应通过网关对外暴露。
 */
@RestController
@RequestMapping("/internal/system/auth")
@Tag(name = "系统管理 - 内部认证")
@RequiredArgsConstructor
@ApiSupport(author = "IRIS")
public class InternalUserAuthController {

    private final UserAuthService userAuthService;

    @PostMapping("/verify")
    @Operation(summary = "校验用户名密码并加载登录用户")
    public Result<LoginUserVo> verify(@RequestBody VerifyLoginRequest request) {
        return Result.success(userAuthService.verifyAndLoadLoginUser(request.getUsername(), request.getPassword()));
    }

    @GetMapping("/login-user/{username}")
    @Operation(summary = "按用户名加载登录用户")
    public Result<LoginUserVo> loadLoginUser(@PathVariable("username") String username) {
        return Result.success(userAuthService.loadLoginUser(username));
    }

    @GetMapping("/login-user-by-id/{userId}")
    @Operation(summary = "按用户 ID 加载登录用户（含邮箱/手机，供通知服务）")
    public Result<LoginUserVo> loadLoginUserById(@PathVariable("userId") Long userId) {
        return Result.success(userAuthService.loadLoginUserById(userId));
    }

    @PostMapping("/register")
    @Operation(summary = "用户注册")
    public Result<LoginUserVo> register(@RequestBody RegisterRequest request) {
        return Result.success(userAuthService.register(request));
    }
}

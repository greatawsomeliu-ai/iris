package com.iris.api.system.feign;

import com.iris.api.feign.InternalTokenFeignConfig;
import com.iris.api.system.dto.RegisterRequest;
import com.iris.api.system.dto.VerifyLoginRequest;
import com.iris.api.system.vo.LoginUserVo;
import com.iris.framework.common.model.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * iris-system 内部用户认证 Feign。
 */
@FeignClient(
        name = "iris-system",
        contextId = "systemUserAuthFeignClient",
        configuration = InternalTokenFeignConfig.class
)
public interface SystemUserAuthFeignClient {

    @PostMapping("/internal/system/auth/verify")
    Result<LoginUserVo> verify(@RequestBody VerifyLoginRequest request);

    @GetMapping("/internal/system/auth/login-user/{username}")
    Result<LoginUserVo> loadLoginUser(@PathVariable("username") String username);

    @GetMapping("/internal/system/auth/login-user-by-id/{userId}")
    Result<LoginUserVo> loadLoginUserById(@PathVariable("userId") Long userId);

    @PostMapping("/internal/system/auth/register")
    Result<LoginUserVo> register(@RequestBody RegisterRequest request);
}

package com.iris.api.feign.fallback;

import com.iris.api.system.dto.RegisterRequest;
import com.iris.api.system.dto.VerifyLoginRequest;
import com.iris.api.system.feign.SystemUserAuthFeignClient;
import com.iris.api.system.vo.LoginUserVo;
import com.iris.framework.common.model.Result;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
public class SystemUserAuthFeignClientFallbackFactory implements FallbackFactory<SystemUserAuthFeignClient> {
    @Override
    public SystemUserAuthFeignClient create(Throwable cause) {
        return new SystemUserAuthFeignClient() {
            @Override
            public Result<LoginUserVo> verify(VerifyLoginRequest request) {
                return FeignFallbackSupport.fail("iris-system", "verify", cause);
            }

            @Override
            public Result<LoginUserVo> loadLoginUser(String username) {
                return FeignFallbackSupport.defaultData("iris-system", "loadLoginUser", null, cause);
            }

            @Override
            public Result<LoginUserVo> loadLoginUserById(Long userId) {
                return FeignFallbackSupport.defaultData("iris-system", "loadLoginUserById", null, cause);
            }

            @Override
            public Result<LoginUserVo> register(RegisterRequest request) {
                return FeignFallbackSupport.fail("iris-system", "register", cause);
            }
        };
    }
}
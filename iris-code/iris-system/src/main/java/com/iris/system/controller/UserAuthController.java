package com.iris.system.controller;

import com.github.xiaoymin.knife4j.annotations.ApiSupport;
import com.iris.framework.common.model.Result;
import com.iris.framework.security.rbac.RbacUserContext;
import com.iris.system.api.UserAuthApi;
import com.iris.api.system.vo.LoginUserVo;
import com.iris.system.service.UserAuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.iris.system.domain.dto.ProfileUpdateRequest;

import java.util.List;

@RestController
@RequestMapping("/system/auth")
@Tag(name = "系统管理 - 认证授权")
@RequiredArgsConstructor
@ApiSupport(author = "IRIS")
public class UserAuthController implements UserAuthApi {

    private final UserAuthService userAuthService;

    @Override
    @GetMapping("/roles/{userId}")
    @Operation(summary = "根据用户ID获取角色列表")
    public List<String> loadRoles(@PathVariable("userId") Long userId) {
        return userAuthService.loadRoles(userId);
    }

    @Override
    @GetMapping("/permissions/{userId}")
    @Operation(summary = "根据用户ID获取权限列表")
    public List<String> loadPermissions(@PathVariable("userId") Long userId) {
        return userAuthService.loadPermissions(userId);
    }

    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "获取当前登录用户信息")
    public Result<LoginUserVo> me() {
        Long userId = RbacUserContext.currentUserId();
        if (userId == null) {
            return Result.fail(40101, "未登录");
        }
        var currentUser = RbacUserContext.currentUser();
        LoginUserVo vo = userAuthService.loadLoginUser(currentUser.getUsername());
        return Result.success(vo);
    }

    @PutMapping("/me")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "更新当前用户个人资料")
    public Result<LoginUserVo> updateMe(@RequestBody ProfileUpdateRequest request) {
        Long userId = RbacUserContext.currentUserId();
        if (userId == null) {
            return Result.fail(40101, "未登录");
        }
        return Result.success(userAuthService.updateProfile(userId, request));
    }
}

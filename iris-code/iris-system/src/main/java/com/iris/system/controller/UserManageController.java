package com.iris.system.controller;

import com.iris.framework.common.model.PageResponse;
import com.iris.framework.common.model.Result;
import com.iris.system.domain.dto.UserQuery;
import com.iris.system.domain.dto.UserRolesRequest;
import com.iris.system.domain.dto.UserSaveRequest;
import com.iris.system.domain.vo.RoleVo;
import com.iris.system.domain.vo.UserVo;
import com.iris.system.service.UserManageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/system/users")
@RequiredArgsConstructor
@Tag(name = "用户管理")
@PreAuthorize("hasAnyAuthority('*')")
public class UserManageController {
    private final UserManageService userManageService;

    @GetMapping("/roles")
    @Operation(summary = "可用角色列表")
    public Result<List<RoleVo>> roles() {
        return Result.success(userManageService.listEnabledRoles());
    }

    @GetMapping("/page")
    @Operation(summary = "用户分页")
    public Result<PageResponse<UserVo>> page(UserQuery query) {
        return Result.success(userManageService.pageUsers(query));
    }

    @GetMapping("/{id}")
    @Operation(summary = "用户详情")
    public Result<UserVo> detail(@PathVariable("id") Long id) {
        return Result.success(userManageService.getUser(id));
    }

    @PostMapping
    @Operation(summary = "新建用户")
    public Result<Long> create(@RequestBody UserSaveRequest request) {
        return Result.success(userManageService.createUser(request));
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新用户")
    public Result<Void> update(@PathVariable("id") Long id, @RequestBody UserSaveRequest request) {
        userManageService.updateUser(id, request);
        return Result.success();
    }

    @PutMapping("/{id}/roles")
    @Operation(summary = "设置用户角色")
    public Result<Void> replaceRoles(@PathVariable("id") Long id, @RequestBody UserRolesRequest request) {
        userManageService.replaceRoles(id, request == null ? null : request.getRoleIds());
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除用户")
    public Result<Void> delete(@PathVariable("id") Long id) {
        userManageService.deleteUser(id);
        return Result.success();
    }
}
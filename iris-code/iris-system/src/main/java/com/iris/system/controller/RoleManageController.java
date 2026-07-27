package com.iris.system.controller;

import com.iris.framework.common.model.PageResponse;
import com.iris.framework.common.model.Result;
import com.iris.system.domain.dto.RoleQuery;
import com.iris.system.domain.dto.RoleSaveRequest;
import com.iris.system.domain.vo.PermissionVo;
import com.iris.system.domain.vo.RoleVo;
import com.iris.system.service.RoleManageService;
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
@RequestMapping("/system/roles")
@RequiredArgsConstructor
@Tag(name = "角色管理")
@PreAuthorize("hasAnyAuthority('*')")
public class RoleManageController {
    private final RoleManageService roleManageService;

    @GetMapping("/permissions")
    @Operation(summary = "可用权限列表（角色分配用）")
    public Result<List<PermissionVo>> permissions() {
        return Result.success(roleManageService.listPermissions());
    }

    @GetMapping("/page")
    @Operation(summary = "角色分页")
    public Result<PageResponse<RoleVo>> page(RoleQuery query) {
        return Result.success(roleManageService.pageRoles(query));
    }

    @GetMapping("/{id}")
    @Operation(summary = "角色详情")
    public Result<RoleVo> detail(@PathVariable("id") Long id) {
        return Result.success(roleManageService.getRole(id));
    }

    @PostMapping
    @Operation(summary = "新建角色")
    public Result<Long> create(@RequestBody RoleSaveRequest request) {
        return Result.success(roleManageService.createRole(request));
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新角色")
    public Result<Void> update(@PathVariable("id") Long id, @RequestBody RoleSaveRequest request) {
        roleManageService.updateRole(id, request);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除角色")
    public Result<Void> delete(@PathVariable("id") Long id) {
        roleManageService.deleteRole(id);
        return Result.success();
    }
}
package com.iris.system.controller;

import com.iris.framework.common.model.PageResponse;
import com.iris.framework.common.model.Result;
import com.iris.system.domain.dto.PermissionQuery;
import com.iris.system.domain.dto.PermissionSaveRequest;
import com.iris.system.domain.vo.PermissionVo;
import com.iris.system.service.PermissionManageService;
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
@RequestMapping("/system/permissions")
@RequiredArgsConstructor
@Tag(name = "权限管理")
@PreAuthorize("hasAnyAuthority('*')")
public class PermissionManageController {
    private final PermissionManageService permissionManageService;

    @GetMapping("/enabled")
    @Operation(summary = "启用权限列表")
    public Result<List<PermissionVo>> enabled() {
        return Result.success(permissionManageService.listEnabled());
    }

    @GetMapping("/page")
    @Operation(summary = "权限分页")
    public Result<PageResponse<PermissionVo>> page(PermissionQuery query) {
        return Result.success(permissionManageService.pagePermissions(query));
    }

    @GetMapping("/{id}")
    @Operation(summary = "权限详情")
    public Result<PermissionVo> detail(@PathVariable("id") Long id) {
        return Result.success(permissionManageService.getPermission(id));
    }

    @PostMapping
    @Operation(summary = "新建权限")
    public Result<Long> create(@RequestBody PermissionSaveRequest request) {
        return Result.success(permissionManageService.createPermission(request));
    }

    @PutMapping("/{id}")
    @Operation(summary = "更新权限")
    public Result<Void> update(@PathVariable("id") Long id, @RequestBody PermissionSaveRequest request) {
        permissionManageService.updatePermission(id, request);
        return Result.success();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除权限")
    public Result<Void> delete(@PathVariable("id") Long id) {
        permissionManageService.deletePermission(id);
        return Result.success();
    }
}

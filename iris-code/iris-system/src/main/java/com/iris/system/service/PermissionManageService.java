package com.iris.system.service;

import com.iris.framework.common.model.PageResponse;
import com.iris.system.domain.dto.PermissionQuery;
import com.iris.system.domain.dto.PermissionSaveRequest;
import com.iris.system.domain.vo.PermissionVo;

import java.util.List;

public interface PermissionManageService {
    List<PermissionVo> listEnabled();

    PageResponse<PermissionVo> pagePermissions(PermissionQuery query);

    PermissionVo getPermission(Long id);

    Long createPermission(PermissionSaveRequest request);

    void updatePermission(Long id, PermissionSaveRequest request);

    void deletePermission(Long id);
}

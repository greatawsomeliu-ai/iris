package com.iris.system.service;

import com.iris.framework.common.model.PageResponse;
import com.iris.system.domain.dto.RoleQuery;
import com.iris.system.domain.dto.RoleSaveRequest;
import com.iris.system.domain.vo.PermissionVo;
import com.iris.system.domain.vo.RoleVo;

import java.util.List;

public interface RoleManageService {
    List<PermissionVo> listPermissions();

    PageResponse<RoleVo> pageRoles(RoleQuery query);

    RoleVo getRole(Long id);

    Long createRole(RoleSaveRequest request);

    void updateRole(Long id, RoleSaveRequest request);

    void deleteRole(Long id);
}
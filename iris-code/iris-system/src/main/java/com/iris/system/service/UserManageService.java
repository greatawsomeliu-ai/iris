package com.iris.system.service;

import com.iris.framework.common.model.PageResponse;
import com.iris.system.domain.dto.UserQuery;
import com.iris.system.domain.dto.UserSaveRequest;
import com.iris.system.domain.vo.RoleVo;
import com.iris.system.domain.vo.UserVo;

import java.util.List;

public interface UserManageService {
    PageResponse<UserVo> pageUsers(UserQuery query);

    UserVo getUser(Long id);

    Long createUser(UserSaveRequest request);

    void updateUser(Long id, UserSaveRequest request);

    void deleteUser(Long id);

    void replaceRoles(Long id, List<Long> roleIds);

    List<RoleVo> listEnabledRoles();
}
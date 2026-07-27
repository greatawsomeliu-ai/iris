package com.iris.system.service;

import com.iris.api.system.dto.RegisterRequest;
import com.iris.api.system.vo.LoginUserVo;
import com.iris.system.domain.dto.ProfileUpdateRequest;

import java.util.List;

public interface UserAuthService {
    LoginUserVo verifyAndLoadLoginUser(String username, String password);

    LoginUserVo loadLoginUser(String username);

    LoginUserVo loadLoginUserById(Long userId);

    LoginUserVo register(RegisterRequest request);

    LoginUserVo updateProfile(Long userId, ProfileUpdateRequest request);

    List<String> loadRoles(Long userId);

    List<String> loadPermissions(Long userId);
}

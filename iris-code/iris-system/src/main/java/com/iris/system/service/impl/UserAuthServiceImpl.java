package com.iris.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.iris.api.system.dto.RegisterRequest;
import com.iris.api.system.vo.LoginUserVo;
import com.iris.framework.common.exception.BizException;
import com.iris.system.domain.dto.ProfileUpdateRequest;
import com.iris.system.domain.entity.SysRole;
import com.iris.system.domain.entity.SysUser;
import com.iris.system.mapper.SysPermissionMapper;
import com.iris.system.mapper.SysRoleMapper;
import com.iris.system.mapper.SysUserMapper;
import com.iris.system.mapper.SysUserRoleMapper;
import com.iris.system.service.UserAuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

@RequiredArgsConstructor
@Service
public class UserAuthServiceImpl extends ServiceImpl<SysUserMapper, SysUser> implements UserAuthService {
    private static final Pattern PHONE_PATTERN = Pattern.compile("^1\\d{10}$|^\\+?[0-9\\-]{6,20}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    private final SysUserMapper sysUserMapper;
    private final SysRoleMapper sysRoleMapper;
    private final SysPermissionMapper sysPermissionMapper;
    private final SysUserRoleMapper sysUserRoleMapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    public LoginUserVo verifyAndLoadLoginUser(String username, String password) {
        if (!StringUtils.hasText(username)) {
            throw new BizException("用户名不能为空");
        }
        if (!StringUtils.hasText(password)) {
            throw new BizException("密码不能为空");
        }

        SysUser user = sysUserMapper.selectByUsername(username)
                .orElseThrow(() -> new BizException("用户名或密码错误"));
        assertUserEnabled(user);
        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new BizException("用户名或密码错误");
        }
        return toLoginUserVo(user);
    }

    @Override
    public LoginUserVo loadLoginUser(String username) {
        SysUser user = sysUserMapper.selectByUsername(username)
                .orElseThrow(() -> new BizException("用户不存在"));
        assertUserEnabled(user);
        return toLoginUserVo(user);
    }

    @Override
    public LoginUserVo loadLoginUserById(Long userId) {
        if (userId == null || userId <= 0) {
            throw new BizException("用户不存在");
        }
        SysUser user = getById(userId);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        return toLoginUserVo(user);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LoginUserVo register(RegisterRequest request) {
        if (request == null || !StringUtils.hasText(request.getUsername())) {
            throw new BizException("账号不能为空");
        }
        if (!StringUtils.hasText(request.getPassword())) {
            throw new BizException("密码不能为空");
        }
        if (!StringUtils.hasText(request.getEmail())) {
            throw new BizException("邮箱不能为空");
        }
        String username = request.getUsername().trim();
        String email = request.getEmail().trim();
        String password = request.getPassword();
        if (username.length() < 3 || username.length() > 64) {
            throw new BizException("账号长度需为 3-64 位");
        }
        if (password.length() < 6 || password.length() > 64) {
            throw new BizException("密码长度需为 6-64 位");
        }
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            throw new BizException("邮箱格式不正确");
        }
        if (sysUserMapper.selectByUsername(username).isPresent()) {
            throw new BizException("账号已存在");
        }
        Long emailCount = count(new LambdaQueryWrapper<SysUser>().eq(SysUser::getEmail, email));
        if (emailCount != null && emailCount > 0) {
            throw new BizException("邮箱已被注册");
        }
        String nickname = StringUtils.hasText(request.getNickname())
                ? request.getNickname().trim()
                : email;
        SysRole userRole = sysRoleMapper.selectOne(new LambdaQueryWrapper<SysRole>()
                .eq(SysRole::getRoleCode, "USER")
                .eq(SysRole::getStatus, 1)
                .last("LIMIT 1"));
        if (userRole == null || userRole.getId() == null) {
            throw new BizException("默认角色 USER 未配置");
        }
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setNickname(nickname);
        user.setEmail(email);
        user.setStatus(1);
        save(user);
        sysUserRoleMapper.insertBatch(user.getId(), Collections.singletonList(userRole.getId()));
        return toLoginUserVo(user);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LoginUserVo updateProfile(Long userId, ProfileUpdateRequest request) {
        if (userId == null || userId <= 0) {
            throw new BizException("未登录");
        }
        if (request == null) {
            throw new BizException("请求不能为空");
        }
        SysUser user = getById(userId);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        assertUserEnabled(user);
        if (StringUtils.hasText(request.getNickname())) {
            user.setNickname(request.getNickname().trim());
        }
        if (request.getPhone() != null) {
            String phone = request.getPhone().trim();
            if (!phone.isEmpty() && !PHONE_PATTERN.matcher(phone).matches()) {
                throw new BizException("手机号格式不正确");
            }
            user.setPhone(phone.isEmpty() ? null : phone);
        }
        if (request.getEmail() != null) {
            String email = request.getEmail().trim();
            if (!email.isEmpty() && !EMAIL_PATTERN.matcher(email).matches()) {
                throw new BizException("邮箱格式不正确");
            }
            user.setEmail(email.isEmpty() ? null : email);
        }
        if (Boolean.TRUE.equals(request.getUpdateAvatar())) {
            Long avatarFileId = request.getAvatarFileId();
            if (avatarFileId != null && avatarFileId <= 0) {
                throw new BizException("头像文件无效");
            }
            user.setAvatarFileId(avatarFileId);
        }
        updateById(user);
        return toLoginUserVo(user);
    }

    private LoginUserVo toLoginUserVo(SysUser user) {
        LoginUserVo vo = new LoginUserVo();
        vo.setUserId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setAvatarFileId(user.getAvatarFileId());
        vo.setPhone(user.getPhone());
        vo.setEmail(user.getEmail());
        vo.setRoles(loadRoles(user.getId()));
        vo.setPermissions(loadPermissions(user.getId()));
        return vo;
    }

    private void assertUserEnabled(SysUser user) {
        if (user.getStatus() != null && user.getStatus() != 1) {
            throw new BizException("账号已禁用");
        }
    }

    @Override
    public List<String> loadRoles(Long userId) {
        if (userId == null) {
            return Collections.emptyList();
        }
        return sysRoleMapper.selectRoleCodesByUserId(userId);
    }

    @Override
    public List<String> loadPermissions(Long userId) {
        if (userId == null) {
            return Collections.emptyList();
        }
        return sysPermissionMapper.selectPermissionCodesByUserId(userId);
    }
}

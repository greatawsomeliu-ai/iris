package com.iris.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.iris.framework.common.exception.BizException;
import com.iris.framework.common.model.PageResponse;
import com.iris.framework.mybatis.util.PageUtils;
import com.iris.framework.security.model.LoginUser;
import com.iris.system.domain.dto.UserQuery;
import com.iris.system.domain.dto.UserSaveRequest;
import com.iris.system.domain.entity.SysRole;
import com.iris.system.domain.entity.SysUser;
import com.iris.system.domain.vo.RoleVo;
import com.iris.system.domain.vo.UserVo;
import com.iris.system.mapper.SysPermissionMapper;
import com.iris.system.mapper.SysRoleMapper;
import com.iris.system.mapper.SysUserMapper;
import com.iris.system.mapper.SysUserRoleMapper;
import com.iris.system.service.UserManageService;
import com.iris.system.support.AdminGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserManageServiceImpl extends ServiceImpl<SysUserMapper, SysUser> implements UserManageService {
    private final SysRoleMapper sysRoleMapper;
    private final SysPermissionMapper sysPermissionMapper;
    private final SysUserRoleMapper sysUserRoleMapper;
    private final PasswordEncoder passwordEncoder;

    @Override
    public PageResponse<UserVo> pageUsers(UserQuery query) {
        AdminGuard.requireAdmin();
        UserQuery q = query == null ? new UserQuery() : query;
        String username = StringUtils.hasText(q.getUsername()) ? q.getUsername().trim() : null;
        String nickname = StringUtils.hasText(q.getNickname()) ? q.getNickname().trim() : null;
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<SysUser>()
                .like(username != null, SysUser::getUsername, username)
                .like(nickname != null, SysUser::getNickname, nickname)
                .eq(q.getStatus() != null, SysUser::getStatus, q.getStatus())
                .orderByDesc(SysUser::getId);
        IPage<SysUser> page = page(PageUtils.toPage(q), wrapper);
        Map<Long, SysRole> roleMap = loadRoleMap();
        return PageUtils.toResponse(page, user -> toUserVo(user, roleMap));
    }

    @Override
    public UserVo getUser(Long id) {
        AdminGuard.requireAdmin();
        return toUserVo(requireUser(id), loadRoleMap());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createUser(UserSaveRequest request) {
        AdminGuard.requireAdmin();
        if (request == null || !StringUtils.hasText(request.getUsername())) {
            throw new BizException("用户名不能为空");
        }
        if (!StringUtils.hasText(request.getPassword())) {
            throw new BizException("密码不能为空");
        }
        if (!StringUtils.hasText(request.getNickname())) {
            throw new BizException("昵称不能为空");
        }
        String username = request.getUsername().trim();
        if (baseMapper.selectByUsername(username).isPresent()) {
            throw new BizException("用户名已存在");
        }
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.getPassword().trim()));
        user.setNickname(request.getNickname().trim());
        user.setStatus(request.getStatus() == null ? 1 : request.getStatus());
        applyProfileFields(user, request);
        save(user);
        replaceRoles(user.getId(), request.getRoleIds());
        return user.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateUser(Long id, UserSaveRequest request) {
        AdminGuard.requireAdmin();
        if (request == null) {
            throw new BizException("请求不能为空");
        }
        SysUser user = requireUser(id);
        if (StringUtils.hasText(request.getNickname())) {
            user.setNickname(request.getNickname().trim());
        }
        if (request.getStatus() != null) {
            if (request.getStatus() != 1 && isOnlyAdminUser(id)) {
                throw new BizException("不可禁用唯一的管理员账号");
            }
            user.setStatus(request.getStatus());
        }
        if (StringUtils.hasText(request.getPassword())) {
            user.setPassword(passwordEncoder.encode(request.getPassword().trim()));
        }
        applyProfileFields(user, request);
        updateById(user);
        if (request.getRoleIds() != null) {
            replaceRolesInternal(id, request.getRoleIds());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteUser(Long id) {
        LoginUser current = AdminGuard.requireAdmin();
        if (current.getUserId().equals(id)) {
            throw new BizException("不可删除当前登录账号");
        }
        requireUser(id);
        if (isOnlyAdminUser(id)) {
            throw new BizException("不可删除唯一的管理员账号");
        }
        sysUserRoleMapper.deleteByUserId(id);
        removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void replaceRoles(Long id, List<Long> roleIds) {
        AdminGuard.requireAdmin();
        requireUser(id);
        replaceRolesInternal(id, roleIds);
    }

    @Override
    public List<RoleVo> listEnabledRoles() {
        AdminGuard.requireAdmin();
        return sysRoleMapper.selectList(new LambdaQueryWrapper<SysRole>()
                        .eq(SysRole::getStatus, 1)
                        .orderByAsc(SysRole::getId))
                .stream()
                .map(role -> {
                    RoleVo vo = new RoleVo();
                    vo.setId(role.getId());
                    vo.setRoleCode(role.getRoleCode());
                    vo.setRoleName(role.getRoleName());
                    vo.setStatus(role.getStatus());
                    return vo;
                })
                .collect(Collectors.toList());
    }

    private void replaceRolesInternal(Long userId, List<Long> roleIds) {
        List<Long> ids = normalizeIds(roleIds);
        if (ids.isEmpty() && isOnlyAdminUser(userId)) {
            throw new BizException("不可清空唯一管理员的角色");
        }
        if (!ids.isEmpty()) {
            Long valid = sysRoleMapper.selectCount(new LambdaQueryWrapper<SysRole>()
                    .in(SysRole::getId, ids)
                    .eq(SysRole::getStatus, 1));
            if (valid == null || valid.intValue() != ids.size()) {
                throw new BizException("存在无效角色");
            }
        }
        boolean removingAdmin = hasAdminRole(userId) && ids.stream().noneMatch(this::isAdminRoleId);
        if (removingAdmin && countAdminUsers() <= 1) {
            throw new BizException("系统至少保留一名管理员");
        }
        sysUserRoleMapper.deleteByUserId(userId);
        if (!ids.isEmpty()) {
            sysUserRoleMapper.insertBatch(userId, ids);
        }
    }

    private boolean isOnlyAdminUser(Long userId) {
        return hasAdminRole(userId) && countAdminUsers() <= 1;
    }

    private boolean hasAdminRole(Long userId) {
        List<String> codes = sysRoleMapper.selectRoleCodesByUserId(userId);
        return codes != null && codes.stream().anyMatch(c -> "ADMIN".equalsIgnoreCase(c));
    }

    private long countAdminUsers() {
        List<SysUser> users = list(new LambdaQueryWrapper<SysUser>().eq(SysUser::getStatus, 1));
        long count = 0;
        for (SysUser user : users) {
            if (hasAdminRole(user.getId())) {
                count++;
            }
        }
        return count;
    }

    private boolean isAdminRoleId(Long roleId) {
        SysRole role = sysRoleMapper.selectById(roleId);
        return role != null && "ADMIN".equalsIgnoreCase(role.getRoleCode());
    }

    private SysUser requireUser(Long id) {
        if (id == null || id <= 0) {
            throw new BizException("用户不存在");
        }
        SysUser user = getById(id);
        if (user == null) {
            throw new BizException("用户不存在");
        }
        return user;
    }

    private Map<Long, SysRole> loadRoleMap() {
        return sysRoleMapper.selectList(null).stream()
                .collect(Collectors.toMap(SysRole::getId, r -> r, (a, b) -> a));
    }

    private UserVo toUserVo(SysUser user, Map<Long, SysRole> roleMap) {
        UserVo vo = new UserVo();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setAvatarFileId(user.getAvatarFileId());
        vo.setPhone(user.getPhone());
        vo.setEmail(user.getEmail());
        vo.setStatus(user.getStatus());
        vo.setCreateTime(user.getCreateTime());
        vo.setUpdateTime(user.getUpdateTime());
        List<Long> roleIds = sysRoleMapper.selectRoleIdsByUserId(user.getId());
        vo.setRoleIds(roleIds == null ? Collections.emptyList() : roleIds);
        List<SysRole> roles = vo.getRoleIds().stream()
                .map(roleMap::get)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        vo.setRoleCodes(roles.stream().map(SysRole::getRoleCode).collect(Collectors.toList()));
        vo.setRoleNames(roles.stream().map(SysRole::getRoleName).collect(Collectors.toList()));
        List<String> permissions = sysPermissionMapper.selectPermissionCodesByUserId(user.getId());
        vo.setPermissions(permissions == null ? Collections.emptyList() : permissions);
        return vo;
    }

    private void applyProfileFields(SysUser user, UserSaveRequest request) {
        if (request.getPhone() != null) {
            String phone = request.getPhone().trim();
            user.setPhone(phone.isEmpty() ? null : phone);
        }
        if (request.getEmail() != null) {
            String email = request.getEmail().trim();
            user.setEmail(email.isEmpty() ? null : email);
        }
        if (Boolean.TRUE.equals(request.getUpdateAvatar())) {
            Long avatarFileId = request.getAvatarFileId();
            if (avatarFileId != null && avatarFileId <= 0) {
                throw new BizException("头像文件无效");
            }
            user.setAvatarFileId(avatarFileId);
        }
    }

    private static List<Long> normalizeIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        return ids.stream().filter(Objects::nonNull).filter(id -> id > 0).distinct().collect(Collectors.toList());
    }
}
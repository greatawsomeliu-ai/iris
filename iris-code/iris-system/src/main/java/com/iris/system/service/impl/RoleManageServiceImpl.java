package com.iris.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.iris.framework.common.exception.BizException;
import com.iris.framework.common.model.PageResponse;
import com.iris.framework.mybatis.util.PageUtils;
import com.iris.system.domain.dto.RoleQuery;
import com.iris.system.domain.dto.RoleSaveRequest;
import com.iris.system.domain.entity.SysPermission;
import com.iris.system.domain.entity.SysRole;
import com.iris.system.domain.vo.PermissionVo;
import com.iris.system.domain.vo.RoleVo;
import com.iris.system.mapper.SysPermissionMapper;
import com.iris.system.mapper.SysRoleMapper;
import com.iris.system.mapper.SysRolePermissionMapper;
import com.iris.system.service.RoleManageService;
import com.iris.system.support.AdminGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RoleManageServiceImpl extends ServiceImpl<SysRoleMapper, SysRole> implements RoleManageService {
    private final SysPermissionMapper sysPermissionMapper;
    private final SysRolePermissionMapper sysRolePermissionMapper;

    @Override
    public List<PermissionVo> listPermissions() {
        AdminGuard.requireAdmin();
        return sysPermissionMapper.selectList(new LambdaQueryWrapper<SysPermission>()
                        .eq(SysPermission::getStatus, 1)
                        .orderByAsc(SysPermission::getId))
                .stream()
                .map(this::toPermissionVo)
                .collect(Collectors.toList());
    }

    @Override
    public PageResponse<RoleVo> pageRoles(RoleQuery query) {
        AdminGuard.requireAdmin();
        RoleQuery q = query == null ? new RoleQuery() : query;
        String roleCode = StringUtils.hasText(q.getRoleCode()) ? q.getRoleCode().trim() : null;
        String roleName = StringUtils.hasText(q.getRoleName()) ? q.getRoleName().trim() : null;
        LambdaQueryWrapper<SysRole> wrapper = new LambdaQueryWrapper<SysRole>()
                .like(roleCode != null, SysRole::getRoleCode, roleCode)
                .like(roleName != null, SysRole::getRoleName, roleName)
                .eq(q.getStatus() != null, SysRole::getStatus, q.getStatus())
                .orderByAsc(SysRole::getId);
        IPage<SysRole> page = page(PageUtils.toPage(q), wrapper);
        Map<Long, SysPermission> permMap = loadPermissionMap();
        return PageUtils.toResponse(page, role -> toRoleVo(role, permMap));
    }

    @Override
    public RoleVo getRole(Long id) {
        AdminGuard.requireAdmin();
        SysRole role = requireRole(id);
        return toRoleVo(role, loadPermissionMap());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRole(RoleSaveRequest request) {
        AdminGuard.requireAdmin();
        validateSave(request, true);
        String code = request.getRoleCode().trim().toUpperCase(Locale.ROOT);
        if (count(new LambdaQueryWrapper<SysRole>().eq(SysRole::getRoleCode, code)) > 0) {
            throw new BizException("角色编码已存在");
        }
        SysRole role = new SysRole();
        role.setRoleCode(code);
        role.setRoleName(request.getRoleName().trim());
        role.setStatus(request.getStatus() == null ? 1 : request.getStatus());
        save(role);
        replacePermissions(role.getId(), request.getPermissionIds());
        return role.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRole(Long id, RoleSaveRequest request) {
        AdminGuard.requireAdmin();
        validateSave(request, false);
        SysRole role = requireRole(id);
        if ("ADMIN".equalsIgnoreCase(role.getRoleCode())
                && StringUtils.hasText(request.getRoleCode())
                && !"ADMIN".equalsIgnoreCase(request.getRoleCode().trim())) {
            throw new BizException("不可修改管理员角色编码");
        }
        if (StringUtils.hasText(request.getRoleCode()) && !"ADMIN".equalsIgnoreCase(role.getRoleCode())) {
            String code = request.getRoleCode().trim().toUpperCase(Locale.ROOT);
            Long dup = count(new LambdaQueryWrapper<SysRole>()
                    .eq(SysRole::getRoleCode, code)
                    .ne(SysRole::getId, id));
            if (dup != null && dup > 0) {
                throw new BizException("角色编码已存在");
            }
            role.setRoleCode(code);
        }
        if (StringUtils.hasText(request.getRoleName())) {
            role.setRoleName(request.getRoleName().trim());
        }
        if (request.getStatus() != null) {
            if ("ADMIN".equalsIgnoreCase(role.getRoleCode()) && request.getStatus() != 1) {
                throw new BizException("不可禁用管理员角色");
            }
            role.setStatus(request.getStatus());
        }
        updateById(role);
        replacePermissions(role.getId(), request.getPermissionIds());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRole(Long id) {
        AdminGuard.requireAdmin();
        SysRole role = requireRole(id);
        if ("ADMIN".equalsIgnoreCase(role.getRoleCode())) {
            throw new BizException("不可删除管理员角色");
        }
        sysRolePermissionMapper.deleteByRoleId(id);
        removeById(id);
    }

    private void replacePermissions(Long roleId, List<Long> permissionIds) {
        sysRolePermissionMapper.deleteByRoleId(roleId);
        List<Long> ids = normalizeIds(permissionIds);
        if (ids.isEmpty()) {
            return;
        }
        Long valid = sysPermissionMapper.selectCount(new LambdaQueryWrapper<SysPermission>()
                .in(SysPermission::getId, ids)
                .eq(SysPermission::getStatus, 1));
        if (valid == null || valid.intValue() != ids.size()) {
            throw new BizException("存在无效权限");
        }
        sysRolePermissionMapper.insertBatch(roleId, ids);
    }

    private void validateSave(RoleSaveRequest request, boolean creating) {
        if (request == null) {
            throw new BizException("请求不能为空");
        }
        if (creating && !StringUtils.hasText(request.getRoleCode())) {
            throw new BizException("角色编码不能为空");
        }
        if (!StringUtils.hasText(request.getRoleName())) {
            throw new BizException("角色名称不能为空");
        }
    }

    private SysRole requireRole(Long id) {
        if (id == null || id <= 0) {
            throw new BizException("角色不存在");
        }
        SysRole role = getById(id);
        if (role == null) {
            throw new BizException("角色不存在");
        }
        return role;
    }

    private Map<Long, SysPermission> loadPermissionMap() {
        return sysPermissionMapper.selectList(null).stream()
                .collect(Collectors.toMap(SysPermission::getId, p -> p, (a, b) -> a));
    }

    private RoleVo toRoleVo(SysRole role, Map<Long, SysPermission> permMap) {
        RoleVo vo = new RoleVo();
        vo.setId(role.getId());
        vo.setRoleCode(role.getRoleCode());
        vo.setRoleName(role.getRoleName());
        vo.setStatus(role.getStatus());
        List<Long> permissionIds = sysRolePermissionMapper.selectPermissionIdsByRoleId(role.getId());
        vo.setPermissionIds(permissionIds == null ? Collections.emptyList() : permissionIds);
        vo.setPermissionCodes(vo.getPermissionIds().stream()
                .map(permMap::get)
                .filter(Objects::nonNull)
                .map(SysPermission::getPermissionCode)
                .collect(Collectors.toList()));
        return vo;
    }

    private PermissionVo toPermissionVo(SysPermission permission) {
        PermissionVo vo = new PermissionVo();
        vo.setId(permission.getId());
        vo.setPermissionCode(permission.getPermissionCode());
        vo.setPermissionName(permission.getPermissionName());
        vo.setStatus(permission.getStatus());
        return vo;
    }

    private static List<Long> normalizeIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        return ids.stream().filter(Objects::nonNull).filter(id -> id > 0).distinct().collect(Collectors.toList());
    }
}
package com.iris.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.iris.framework.common.exception.BizException;
import com.iris.framework.common.model.PageResponse;
import com.iris.framework.mybatis.util.PageUtils;
import com.iris.system.domain.dto.PermissionQuery;
import com.iris.system.domain.dto.PermissionSaveRequest;
import com.iris.system.domain.entity.SysPermission;
import com.iris.system.domain.vo.PermissionVo;
import com.iris.system.mapper.SysPermissionMapper;
import com.iris.system.mapper.SysRolePermissionMapper;
import com.iris.system.service.PermissionManageService;
import com.iris.system.support.AdminGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PermissionManageServiceImpl extends ServiceImpl<SysPermissionMapper, SysPermission>
        implements PermissionManageService {
    private final SysRolePermissionMapper sysRolePermissionMapper;

    @Override
    public List<PermissionVo> listEnabled() {
        AdminGuard.requireAdmin();
        return list(new LambdaQueryWrapper<SysPermission>()
                        .eq(SysPermission::getStatus, 1)
                        .orderByAsc(SysPermission::getId))
                .stream()
                .map(this::toVo)
                .collect(Collectors.toList());
    }

    @Override
    public PageResponse<PermissionVo> pagePermissions(PermissionQuery query) {
        AdminGuard.requireAdmin();
        PermissionQuery q = query == null ? new PermissionQuery() : query;
        String code = StringUtils.hasText(q.getPermissionCode()) ? q.getPermissionCode().trim() : null;
        String name = StringUtils.hasText(q.getPermissionName()) ? q.getPermissionName().trim() : null;
        LambdaQueryWrapper<SysPermission> wrapper = new LambdaQueryWrapper<SysPermission>()
                .like(code != null, SysPermission::getPermissionCode, code)
                .like(name != null, SysPermission::getPermissionName, name)
                .eq(q.getStatus() != null, SysPermission::getStatus, q.getStatus())
                .orderByAsc(SysPermission::getId);
        IPage<SysPermission> page = page(PageUtils.toPage(q), wrapper);
        return PageUtils.toResponse(page, this::toVo);
    }

    @Override
    public PermissionVo getPermission(Long id) {
        AdminGuard.requireAdmin();
        return toVo(requirePermission(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createPermission(PermissionSaveRequest request) {
        AdminGuard.requireAdmin();
        validateSave(request, true);
        String code = normalizeCode(request.getPermissionCode());
        if (count(new LambdaQueryWrapper<SysPermission>().eq(SysPermission::getPermissionCode, code)) > 0) {
            throw new BizException("权限编码已存在");
        }
        SysPermission permission = new SysPermission();
        permission.setPermissionCode(code);
        permission.setPermissionName(request.getPermissionName().trim());
        permission.setStatus(request.getStatus() == null ? 1 : request.getStatus());
        save(permission);
        return permission.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updatePermission(Long id, PermissionSaveRequest request) {
        AdminGuard.requireAdmin();
        validateSave(request, false);
        SysPermission permission = requirePermission(id);
        if ("*".equals(permission.getPermissionCode())) {
            if (StringUtils.hasText(request.getPermissionCode())
                    && !"*".equals(normalizeCode(request.getPermissionCode()))) {
                throw new BizException("不可修改超级权限编码");
            }
            if (request.getStatus() != null && request.getStatus() != 1) {
                throw new BizException("不可禁用超级权限");
            }
        }
        if (StringUtils.hasText(request.getPermissionCode()) && !"*".equals(permission.getPermissionCode())) {
            String code = normalizeCode(request.getPermissionCode());
            Long dup = count(new LambdaQueryWrapper<SysPermission>()
                    .eq(SysPermission::getPermissionCode, code)
                    .ne(SysPermission::getId, id));
            if (dup != null && dup > 0) {
                throw new BizException("权限编码已存在");
            }
            permission.setPermissionCode(code);
        }
        if (StringUtils.hasText(request.getPermissionName())) {
            permission.setPermissionName(request.getPermissionName().trim());
        }
        if (request.getStatus() != null) {
            permission.setStatus(request.getStatus());
        }
        updateById(permission);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deletePermission(Long id) {
        AdminGuard.requireAdmin();
        SysPermission permission = requirePermission(id);
        if ("*".equals(permission.getPermissionCode())) {
            throw new BizException("不可删除超级权限");
        }
        int used = sysRolePermissionMapper.countByPermissionId(id);
        if (used > 0) {
            throw new BizException("权限已被角色引用，无法删除");
        }
        removeById(id);
    }

    private void validateSave(PermissionSaveRequest request, boolean creating) {
        if (request == null) {
            throw new BizException("请求不能为空");
        }
        if (creating && !StringUtils.hasText(request.getPermissionCode())) {
            throw new BizException("权限编码不能为空");
        }
        if (!StringUtils.hasText(request.getPermissionName())) {
            throw new BizException("权限名称不能为空");
        }
    }

    private SysPermission requirePermission(Long id) {
        if (id == null || id <= 0) {
            throw new BizException("权限不存在");
        }
        SysPermission permission = getById(id);
        if (permission == null) {
            throw new BizException("权限不存在");
        }
        return permission;
    }

    private PermissionVo toVo(SysPermission permission) {
        PermissionVo vo = new PermissionVo();
        vo.setId(permission.getId());
        vo.setPermissionCode(permission.getPermissionCode());
        vo.setPermissionName(permission.getPermissionName());
        vo.setStatus(permission.getStatus());
        return vo;
    }

    private static String normalizeCode(String code) {
        String trimmed = code.trim();
        if ("*".equals(trimmed)) {
            return "*";
        }
        return trimmed.toUpperCase(Locale.ROOT);
    }
}

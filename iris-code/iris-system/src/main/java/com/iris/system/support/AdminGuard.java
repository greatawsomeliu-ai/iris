package com.iris.system.support;

import com.iris.framework.common.exception.BizException;
import com.iris.framework.security.model.LoginUser;
import com.iris.framework.security.rbac.RbacUserContext;

public final class AdminGuard {
    private AdminGuard() {
    }

    public static LoginUser requireAdmin() {
        LoginUser user = RbacUserContext.currentUser();
        if (user == null || user.getUserId() == null) {
            throw new BizException("未登录");
        }
        boolean admin = (user.getPermissions() != null && user.getPermissions().contains("*"))
                || (user.getRoles() != null
                && user.getRoles().stream().anyMatch(role -> "ADMIN".equalsIgnoreCase(role)));
        if (!admin) {
            throw new BizException("仅管理员可操作");
        }
        return user;
    }
}
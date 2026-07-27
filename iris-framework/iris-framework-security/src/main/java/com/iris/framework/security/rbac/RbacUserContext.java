package com.iris.framework.security.rbac;

import com.iris.framework.security.context.DelegatedUserHolder;
import com.iris.framework.security.context.SecurityContextHolderUtil;
import com.iris.framework.security.model.LoginUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 从 Spring Security 上下文读取当前登录用户。
 */
public final class RbacUserContext {
    private RbacUserContext() {
    }

    public static LoginUser currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof LoginUser loginUser) {
            return loginUser;
        }
        LoginUser fromHolder = SecurityContextHolderUtil.getCurrentUser();
        if (fromHolder != null && fromHolder.getUserId() != null) {
            return fromHolder;
        }
        return DelegatedUserHolder.get();
    }

    public static Long currentUserId() {
        LoginUser loginUser = currentUser();
        return loginUser == null ? null : loginUser.getUserId();
    }

    public static String currentUsername() {
        LoginUser loginUser = currentUser();
        return loginUser == null ? null : loginUser.getUsername();
    }

    public static Authentication currentAuthentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }
}

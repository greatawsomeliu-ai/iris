package com.iris.framework.security.service;

import com.iris.framework.security.context.SecurityContextHolderUtil;
import com.iris.framework.security.model.LoginUser;

public class SecurityUserContextService {
    public LoginUser getCurrentUser() {
        return SecurityContextHolderUtil.getCurrentUser();
    }

    public Long getCurrentUserId() {
        LoginUser currentUser = getCurrentUser();
        return currentUser == null ? null : currentUser.getUserId();
    }

    public void clear() {
        SecurityContextHolderUtil.clear();
    }
}

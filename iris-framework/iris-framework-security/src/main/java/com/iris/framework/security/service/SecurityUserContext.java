package com.iris.framework.security.service;

import com.iris.framework.security.context.SecurityContextHolderUtil;
import com.iris.framework.security.model.LoginUser;

public class SecurityUserContext {
    public LoginUser currentUser() {
        return SecurityContextHolderUtil.getCurrentUser();
    }

    public Long currentUserId() {
        LoginUser currentUser = currentUser();
        return currentUser == null ? null : currentUser.getUserId();
    }
}

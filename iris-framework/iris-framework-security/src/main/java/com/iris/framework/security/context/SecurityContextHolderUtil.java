package com.iris.framework.security.context;

import com.iris.framework.security.model.LoginUser;

public final class SecurityContextHolderUtil {
    private static final ThreadLocal<LoginUser> CURRENT_USER = new ThreadLocal<>();

    private SecurityContextHolderUtil() {
    }

    public static void setCurrentUser(LoginUser loginUser) {
        CURRENT_USER.set(loginUser);
    }

    public static LoginUser getCurrentUser() {
        return CURRENT_USER.get();
    }

    public static void clear() {
        CURRENT_USER.remove();
    }
}

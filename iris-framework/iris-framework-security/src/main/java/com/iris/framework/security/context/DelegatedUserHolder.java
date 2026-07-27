package com.iris.framework.security.context;

import com.iris.framework.security.model.LoginUser;

/**
 * Explicit login-user holder for async / Feign threads where Spring Security
 * ThreadLocal context may be missing (e.g. SSE worker, tool executor).
 */
public final class DelegatedUserHolder {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    private DelegatedUserHolder() {
    }

    public static void set(LoginUser user) {
        if (user == null || user.getUserId() == null) {
            HOLDER.remove();
            return;
        }
        HOLDER.set(user);
    }

    public static LoginUser get() {
        return HOLDER.get();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
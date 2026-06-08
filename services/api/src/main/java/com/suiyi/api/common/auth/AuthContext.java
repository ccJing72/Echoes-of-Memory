package com.suiyi.api.common.auth;

import com.suiyi.api.common.exception.BusinessException;
import org.springframework.http.HttpStatus;

public final class AuthContext {

    private static final ThreadLocal<AuthenticatedUser> USER_HOLDER = new ThreadLocal<>();

    private AuthContext() {
    }

    public static void setCurrentUser(AuthenticatedUser user) {
        USER_HOLDER.set(user);
    }

    public static AuthenticatedUser currentUser() {
        return USER_HOLDER.get();
    }

    public static AuthenticatedUser currentUserRequired() {
        AuthenticatedUser currentUser = currentUser();
        if (currentUser == null) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "common.unauthorized", "请先登录后再操作");
        }
        return currentUser;
    }

    public static void clear() {
        USER_HOLDER.remove();
    }
}

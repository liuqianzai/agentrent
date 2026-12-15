package com.agentrent.common;

/**
 * 当前登录用户上下文
 */
public final class UserContext {

    private static final ThreadLocal<JwtUtil.AuthUser> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(JwtUtil.AuthUser user) {
        HOLDER.set(user);
    }

    public static JwtUtil.AuthUser get() {
        return HOLDER.get();
    }

    public static Long getUserId() {
        JwtUtil.AuthUser user = HOLDER.get();
        return user != null ? user.userId() : null;
    }

    public static Long requireUserId() {
        Long userId = getUserId();
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        return userId;
    }

    public static String getRole() {
        JwtUtil.AuthUser user = HOLDER.get();
        return user != null ? user.role() : null;
    }

    public static void clear() {
        HOLDER.remove();
    }
}

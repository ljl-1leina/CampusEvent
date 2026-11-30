package com.campusevent.common.context;

import com.campusevent.common.exception.BizException;

/**
 * 当前登录用户的 ThreadLocal 持有者。
 * 写值在拦截器 preHandle，清理在 afterCompletion，两者必须成对。
 */
public final class UserContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(LoginUser loginUser) {
        HOLDER.set(loginUser);
    }

    public static void clear() {
        HOLDER.remove();
    }

    /**
     * 是否已有登录态。鉴权拦截器用它判断，避免捕获异常。
     */
    public static boolean isPresent() {
        return HOLDER.get() != null;
    }

    /**
     * 取当前登录用户。未登录时抛 401，避免调用方拿到 null 再 NPE。
     */
    public static LoginUser get() {
        LoginUser loginUser = HOLDER.get();
        if (loginUser == null) {
            throw new BizException(401, "请先登录");
        }
        return loginUser;
    }

    public static Long getUserId() {
        return get().userId();
    }

    public static Integer getRole() {
        return get().role();
    }

    public static String getToken() {
        return get().token();
    }
}

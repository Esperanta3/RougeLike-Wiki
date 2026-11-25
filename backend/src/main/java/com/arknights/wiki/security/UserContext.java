package com.arknights.wiki.security;

import com.arknights.wiki.common.BizException;
import com.arknights.wiki.common.ResultCode;

/**
 * 当前请求的登录用户上下文。
 *
 * <p>用 ThreadLocal 保存，请求结束（afterCompletion）必须清理，
 * 否则线程池复用会造成用户身份串号——这是实践中最容易踩的坑。</p>
 */
public final class UserContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    public static LoginUser get() {
        return HOLDER.get();
    }

    /** 获取当前用户，未登录直接抛 401 */
    public static LoginUser require() {
        LoginUser user = HOLDER.get();
        if (user == null) {
            throw new BizException(ResultCode.UNAUTHORIZED);
        }
        return user;
    }

    public static Long userId() {
        return require().getId();
    }

    public static boolean isAdmin() {
        LoginUser user = HOLDER.get();
        return user != null && user.isAdmin();
    }

    public static void clear() {
        HOLDER.remove();
    }
}

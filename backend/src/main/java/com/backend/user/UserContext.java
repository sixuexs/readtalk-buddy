package com.backend.user;

/**
 * 当前请求的用户上下文（ThreadLocal）。
 *
 * <p>由 {@code UserAuthInterceptor} 在校验用户 token 后写入，请求结束时清理。
 * 未设置时（单测、种子初始化、后台管理端跨用户调用）默认按演示用户 {@link #DEFAULT_USER_ID} 处理。
 */
public final class UserContext {

    /** 演示用户 / 历史单用户数据的归属 ID。 */
    public static final long DEFAULT_USER_ID = 1L;

    private static final ThreadLocal<Long> CURRENT = new ThreadLocal<>();

    private UserContext() {
    }

    /** 当前登录用户 ID；未经过用户拦截器时回退为演示用户 1。 */
    public static long currentUserId() {
        Long id = CURRENT.get();
        return id == null ? DEFAULT_USER_ID : id;
    }

    /** 当前登录用户 ID；未经用户拦截器时为 null（用于区分"系统/管理端调用"与"用户请求"）。 */
    public static Long currentUserIdOrNull() {
        return CURRENT.get();
    }

    public static void set(Long userId) {
        if (userId == null) {
            CURRENT.remove();
        } else {
            CURRENT.set(userId);
        }
    }

    public static void clear() {
        CURRENT.remove();
    }

    /** 以指定用户身份执行，退出后恢复原上下文（种子初始化、事件补处理等场景）。 */
    public static <T> T callAs(long userId, java.util.function.Supplier<T> action) {
        Long prev = CURRENT.get();
        CURRENT.set(userId);
        try {
            return action.get();
        } finally {
            if (prev == null) {
                CURRENT.remove();
            } else {
                CURRENT.set(prev);
            }
        }
    }

    public static void runAs(long userId, Runnable action) {
        callAs(userId, () -> {
            action.run();
            return null;
        });
    }
}

package com.backend.user;

/**
 * 数据归属判定工具。
 *
 * <p>规则：
 * <ul>
 *   <li>历史文档 userId 为 null 时归属演示用户 1（与启动 backfill 口径一致，兼容单测夹具）；</li>
 *   <li>未设置用户上下文（管理端 / 定时任务 / 单测直接调用）视为系统视角，不限制归属；</li>
 *   <li>UserContext 已设置时，只能访问自己的文档。</li>
 * </ul>
 */
public final class UserScope {

    private UserScope() {
    }

    /** 文档是否归属指定用户；文档 userId 为 null 时按演示用户 1 处理。 */
    public static boolean ownedBy(Long ownerId, long userId) {
        if (ownerId == null) {
            return userId == UserContext.DEFAULT_USER_ID;
        }
        return ownerId.longValue() == userId;
    }

    /** 当前上下文是否可访问该归属的文档（系统视角全部可访问）。 */
    public static boolean accessible(Long ownerId) {
        Long current = UserContext.currentUserIdOrNull();
        return current == null || ownedBy(ownerId, current);
    }
}

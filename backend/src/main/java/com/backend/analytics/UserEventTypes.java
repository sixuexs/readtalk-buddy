package com.backend.analytics;

/**
 * 用户行为事件类型（只记录动作元数据：谁、做了什么、作用于哪个主题，不存储对话内容/联系人）。
 *
 * <p>采集点全部在服务端成功写入处，不依赖客户端埋点；历史数据由 {@code UserEventBackfill}
 * 从会话时间回填，保证分析页上线即有可看的历史序列。
 */
public final class UserEventTypes {

    /** 成功登录（含小程序/浏览器用户端）。 */
    public static final String LOGIN = "login";
    /** 开启一场情景模拟训练会话。 */
    public static final String SESSION_START = "session_start";
    /** 会话评分完成。 */
    public static final String SESSION_SCORED = "session_scored";
    /** 查看周报列表/周报页且存在周报。 */
    public static final String REPORT_VIEW = "report_view";
    /** 打开训练计划页。 */
    public static final String PLAN_VIEW = "plan_view";
    /** 采纳下周计划草稿。 */
    public static final String PLAN_ADOPT = "plan_adopt";
    /** 查看个人画像页。 */
    public static final String PROFILE_VIEW = "profile_view";

    private UserEventTypes() {
    }
}

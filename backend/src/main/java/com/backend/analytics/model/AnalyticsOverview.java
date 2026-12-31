package com.backend.analytics.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * 活跃度总览（GET /api/admin/analytics/overview）。
 *
 * <p>只输出平台级匿名聚合：不含用户对话内容与社交关系数据。
 * <ul>
 *   <li>{@code active}：窗口内产生任一事件（登录/训练/查看计划等）的去重用户数（访问活跃）；</li>
 *   <li>{@code training}：窗口内完成≥1 场已评分训练（session_scored）的去重用户数（训练活跃）。</li>
 * </ul>
 */
@Data
@NoArgsConstructor
public class AnalyticsOverview {

    private int days;

    private Summary summary = new Summary();

    private List<DailyPoint> daily = new ArrayList<>();

    @Data
    @NoArgsConstructor
    public static class Summary {
        private long totalUsers;
        private long enabledUsers;
        /** 统计窗口内新注册用户数。 */
        private long newUsers;
        private ActiveUsers active = new ActiveUsers();
        private ActiveUsers training = new ActiveUsers();
        /** 统计窗口内创建的会话数 / 已评分数 / 均分（无已评分为 null）。 */
        private long sessionsTotal;
        private long sessionsScored;
        private Double overallAvgScore;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ActiveUsers {
        private long today;
        private long last7Days;
        private long last30Days;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DailyPoint {
        /** 本地日期 yyyy-MM-dd。 */
        private String date;
        private long newUsers;
        private long activeUsers;
        private long trainingUsers;
    }
}

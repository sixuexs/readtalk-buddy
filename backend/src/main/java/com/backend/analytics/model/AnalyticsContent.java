package com.backend.analytics.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * 内容（主题 / 性格）表现与留存（GET /api/admin/analytics/content）。
 *
 * <p>按训练场次分组，衡量“练完之后有没有回来继续练”：
 * followup7dRate = 训练该主题后 7 日内再次开启任何训练的场次占比；
 * 仅统计已经过完 7 天观察窗的场次（eligibleSessions），避免近期场次拉低结果。
 */
@Data
@NoArgsConstructor
public class AnalyticsContent {

    private int days;
    private List<Item> themes = new ArrayList<>();
    private List<Item> personalities = new ArrayList<>();

    @Data
    @NoArgsConstructor
    public static class Item {
        private String name;
        private long sessions;
        private long scored;
        /** 场均分；无已评分为 null。 */
        private Double avgScore;
        /** 已过 7 日观察窗的场次数。 */
        private long eligibleSessions;
        private long followedSessions;
        /** 7 日内回访率；eligibleSessions=0 时为 null。 */
        private Double followup7dRate;
    }
}

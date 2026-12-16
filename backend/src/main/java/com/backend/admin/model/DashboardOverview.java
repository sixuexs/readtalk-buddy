package com.backend.admin.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 后台仪表盘总览（GET /api/admin/dashboard/overview）。
 *
 * <p>JSON 结构：{counts, score, subSkills, intimacyDistribution, growth}。
 * 全部字段由 {@code AdminDashboardService} 在演示级数据量下内存聚合产生；
 * 无数据时数值为 0、列表为空（subSkills 恒为 16 项，intimacyDistribution 恒为 3 段）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DashboardOverview {

    private Counts counts;
    private Score score;
    private List<SubSkillStat> subSkills = new ArrayList<>();
    private List<Bucket> intimacyDistribution = new ArrayList<>();
    private Growth growth;

    /** 统计卡：会话/联系人/虚拟角色/预警总数。 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Counts {
        private long conversationsTotal;
        private long conversationsScored;
        private long conversationsUnscored;
        private long originSimulation;
        private long originOffline;
        private long contactsTotal;
        private long virtualCharactersTotal;
        private long warningsTotal;
    }

    /** 评分区：总分均值 + 五维均值 + 分数段分布 + 最近趋势。 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Score {
        private double overallAvg;
        private DimensionAvgs dimensionAvgs;
        private List<Bucket> distribution = new ArrayList<>();
        private List<TrendPoint> trend = new ArrayList<>();
    }

    /** 五维均值（只统计已评分且 evaluation 非空的会话）。 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DimensionAvgs {
        private double clarity;
        private double logicality;
        private double empathyListening;
        private double interactivity;
        private double relaxation;
    }

    /** 通用计数桶（分数段 / 亲密度区间）。 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Bucket {
        private String label;
        private long count;
    }

    /** 评分趋势点（最近 20 场已评分会话，按 createdAt 正序）。 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TrendPoint {
        private String sessionId;
        private String theme;
        private Integer score;
        private LocalDateTime createdAt;
    }

    /** 16 项子技能聚合（词典顺序来自 SubSkillConstants.ALL）。 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SubSkillStat {
        private String key;
        private String cnName;
        private String dimension;
        /** 近 N 场含分均值；画像缺失或无样本时为 null。 */
        private Integer avg;
        private int sampleCount;
    }

    /** 成长区：连续训练天数 / 最佳连续 / 徽章数。 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Growth {
        private int streakDays;
        private int bestStreak;
        private int badgesCount;
    }
}

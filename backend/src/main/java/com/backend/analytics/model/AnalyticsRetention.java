package com.backend.analytics.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * 注册周 Cohort 留存矩阵（GET /api/admin/analytics/retention）。
 *
 * <p>按注册所在自然周（周一为起点，本地时区）分组；偏移周 offset=0 为注册当周，
 * 每周活跃定义为该周内至少完成 1 场已评分训练（session_scored）。
 * 未到来的周不输出 cell。
 */
@Data
@NoArgsConstructor
public class AnalyticsRetention {

    private int weeks;
    private List<Cohort> cohorts = new ArrayList<>();

    @Data
    @NoArgsConstructor
    public static class Cohort {
        /** 注册周周一日期 yyyy-MM-dd。 */
        private String week;
        private long registered;
        private List<Cell> cells = new ArrayList<>();
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Cell {
        /** 注册后第几周（0=注册当周）。 */
        private int offset;
        private long active;
        /** active / registered；registered=0 时为 null。 */
        private Double rate;
    }
}

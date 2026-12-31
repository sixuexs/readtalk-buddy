package com.backend.analytics.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * 新用户激活漏斗（GET /api/admin/analytics/funnel）。
 *
 * <p>统计窗口内注册的用户，按事件推进：
 * 注册 → 开始首场训练 → 首场获得评分 → 7 日内开启第二场 → 注册次周仍训练。
 */
@Data
@NoArgsConstructor
public class AnalyticsFunnel {

    private int days;
    private long cohortSize;
    private List<Step> steps = new ArrayList<>();

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Step {
        private String key;
        private String label;
        private long count;
        /** 相对注册总数（cohortSize）的转化率；cohortSize=0 时为 null。 */
        private Double rate;
        /** 相对上一步的转化率；首步为 null，上一步为 0 时为 null。 */
        private Double stepRate;
    }
}

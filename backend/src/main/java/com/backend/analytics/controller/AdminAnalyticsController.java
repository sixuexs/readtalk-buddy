package com.backend.analytics.controller;

import com.backend.analytics.model.AnalyticsContent;
import com.backend.analytics.model.AnalyticsFunnel;
import com.backend.analytics.model.AnalyticsOverview;
import com.backend.analytics.model.AnalyticsRetention;
import com.backend.analytics.service.AnalyticsService;
import com.backend.model.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 活跃度分析端点（管理端）。鉴权由 AdminAuthInterceptor 统一处理（/api/admin/** 全拦截）。
 *
 * <p>所有响应均为平台级匿名聚合，只含用户规模、活跃、留存与内容表现指标，
 * 不返回任何对话内容、评分评语或社交关系数据。
 */
@RestController
@RequestMapping("/api/admin/analytics")
@RequiredArgsConstructor
public class AdminAnalyticsController {

    private final AnalyticsService analyticsService;

    /** GET /api/admin/analytics/overview?days=30 — 规模/活跃趋势（任一事件 vs 已评分训练）。 */
    @GetMapping("/overview")
    public ApiResponse<AnalyticsOverview> overview(@RequestParam(required = false) Integer days) {
        return ApiResponse.ok(analyticsService.overview(days));
    }

    /** GET /api/admin/analytics/funnel?days=90 — 新用户激活漏斗。 */
    @GetMapping("/funnel")
    public ApiResponse<AnalyticsFunnel> funnel(@RequestParam(required = false) Integer days) {
        return ApiResponse.ok(analyticsService.funnel(days));
    }

    /** GET /api/admin/analytics/retention?weeks=8 — 注册周 Cohort 留存矩阵。 */
    @GetMapping("/retention")
    public ApiResponse<AnalyticsRetention> retention(@RequestParam(required = false) Integer weeks) {
        return ApiResponse.ok(analyticsService.retention(weeks));
    }

    /** GET /api/admin/analytics/content?days=30 — 主题/性格场次、评分与 7 日回访率。 */
    @GetMapping("/content")
    public ApiResponse<AnalyticsContent> content(@RequestParam(required = false) Integer days) {
        return ApiResponse.ok(analyticsService.content(days));
    }
}

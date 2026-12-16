package com.backend.admin.controller;

import com.backend.admin.model.DashboardOverview;
import com.backend.admin.service.AdminDashboardService;
import com.backend.model.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台仪表盘端点。鉴权由 AdminAuthInterceptor 统一处理（/api/admin/** 全拦截），
 * 控制器只做参数透传，不含鉴权逻辑。
 */
@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
public class AdminDashboardController {

    private final AdminDashboardService dashboardService;

    /** GET /api/admin/dashboard/overview → ApiResponse.ok(DashboardOverview)。 */
    @GetMapping("/overview")
    public ApiResponse<DashboardOverview> overview() {
        return ApiResponse.ok(dashboardService.overview());
    }
}

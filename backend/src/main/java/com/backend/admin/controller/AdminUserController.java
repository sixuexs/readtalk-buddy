package com.backend.admin.controller;

import com.backend.admin.model.AdminApiException;
import com.backend.admin.model.AdminUserRow;
import com.backend.admin.model.PageResult;
import com.backend.admin.security.AdminAuthInterceptor;
import com.backend.admin.service.AdminUserService;
import com.backend.model.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 后台用户管理端点（查看 / 搜索 / 启用停用）。
 * 鉴权由 AdminAuthInterceptor 统一处理；写操作取操作人/IP 传服务层写审计。
 */
@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminUserService userService;

    /**
     * GET /api/admin/users?page=1&amp;size=20&amp;keyword=&amp;enabled=
     */
    @GetMapping
    public ApiResponse<PageResult<AdminUserRow>> list(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Boolean enabled) {
        int safePage = page == null ? 1 : page;
        int safeSize = size == null ? AdminUserService.DEFAULT_PAGE_SIZE : size;
        return ApiResponse.ok(userService.query(safePage, safeSize, keyword, enabled));
    }

    /** GET /api/admin/users/{id} → {user, profile}；不存在 404。 */
    @GetMapping("/{id}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable String id) {
        return ApiResponse.ok(userService.detail(parseId(id)));
    }

    /** POST /api/admin/users/{id}/enable → 启用用户（已启用幂等）。 */
    @PostMapping("/{id}/enable")
    public ApiResponse<AdminUserRow> enable(@PathVariable String id, HttpServletRequest request) {
        return ApiResponse.ok(userService.setEnabled(parseId(id), true,
                AdminAuthInterceptor.usernameOf(request), AdminAuthController.clientIp(request)));
    }

    /** POST /api/admin/users/{id}/disable → 停用用户（同时使已签发 token 失效）。 */
    @PostMapping("/{id}/disable")
    public ApiResponse<AdminUserRow> disable(@PathVariable String id, HttpServletRequest request) {
        return ApiResponse.ok(userService.setEnabled(parseId(id), false,
                AdminAuthInterceptor.usernameOf(request), AdminAuthController.clientIp(request)));
    }

    private static long parseId(String raw) {
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            throw new AdminApiException(400, "用户 ID 不合法");
        }
    }
}

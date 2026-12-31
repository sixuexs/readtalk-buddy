package com.backend.admin.controller;

import com.backend.admin.model.AdminAccountRow;
import com.backend.admin.model.AdminApiException;
import com.backend.admin.model.AdminCreateRequest;
import com.backend.admin.model.AdminResetPasswordRequest;
import com.backend.admin.security.AdminAuthInterceptor;
import com.backend.admin.service.AdminAccountService;
import com.backend.model.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 管理员账号管理端点（/api/admin/admins/**，需管理员 token）。
 *
 * <p>操作人一律取自拦截器写入的登录用户名；写操作写审计。
 */
@RestController
@RequestMapping("/api/admin/admins")
@RequiredArgsConstructor
public class AdminAccountController {

    private final AdminAccountService service;

    /** 管理员列表（含是否本人标记）。 */
    @GetMapping
    public ApiResponse<?> list(HttpServletRequest http) {
        return ApiResponse.ok(Map.of("items", service.list(operator(http))));
    }

    /** 新增管理员。 */
    @PostMapping
    public ApiResponse<AdminAccountRow> create(@RequestBody AdminCreateRequest req, HttpServletRequest http) {
        String operator = operator(http);
        return ApiResponse.ok(service.create(operator, req.getUsername(), req.getPassword(),
                AdminAuthController.clientIp(http)));
    }

    /** 启用管理员。 */
    @PostMapping("/{id}/enable")
    public ApiResponse<AdminAccountRow> enable(@PathVariable String id, HttpServletRequest http) {
        String operator = operator(http);
        return ApiResponse.ok(service.setEnabled(operator, id, true, AdminAuthController.clientIp(http)));
    }

    /** 停用管理员（立即吊销其已签发 token）。 */
    @PostMapping("/{id}/disable")
    public ApiResponse<AdminAccountRow> disable(@PathVariable String id, HttpServletRequest http) {
        String operator = operator(http);
        return ApiResponse.ok(service.setEnabled(operator, id, false, AdminAuthController.clientIp(http)));
    }

    /** 重置其他管理员密码（旧密码与旧 token 立即失效）。 */
    @PostMapping("/{id}/reset-password")
    public ApiResponse<?> resetPassword(@PathVariable String id,
                                        @RequestBody AdminResetPasswordRequest req,
                                        HttpServletRequest http) {
        String operator = operator(http);
        service.resetPassword(operator, id, req.getNewPassword(), AdminAuthController.clientIp(http));
        return ApiResponse.ok(Map.of("reset", true));
    }

    private static String operator(HttpServletRequest http) {
        String username = AdminAuthInterceptor.usernameOf(http);
        if (username == null) {
            throw new AdminApiException(401, "未登录或登录已过期");
        }
        return username;
    }
}

package com.backend.admin.controller;

import com.backend.admin.model.AdminApiException;
import com.backend.admin.model.ChangePasswordRequest;
import com.backend.admin.model.LoginRequest;
import com.backend.admin.security.AdminAuthInterceptor;
import com.backend.admin.service.AdminAuthService;
import com.backend.model.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 后台认证端点。login 由拦截器放行；me/password 需 Bearer token。
 */
@RestController
@RequestMapping("/api/admin/auth")
@RequiredArgsConstructor
public class AdminAuthController {

    private final AdminAuthService service;

    @PostMapping("/login")
    public ApiResponse<?> login(@RequestBody LoginRequest req, HttpServletRequest http) {
        return ApiResponse.ok(service.login(req.getUsername(), req.getPassword(), clientIp(http)));
    }

    @GetMapping("/me")
    public ApiResponse<?> me(HttpServletRequest http) {
        String username = AdminAuthInterceptor.usernameOf(http);
        if (username == null) {
            throw new AdminApiException(401, "未登录或登录已过期");
        }
        return ApiResponse.ok(Map.of("username", username));
    }

    @PostMapping("/password")
    public ApiResponse<?> password(@RequestBody ChangePasswordRequest req, HttpServletRequest http) {
        String username = AdminAuthInterceptor.usernameOf(http);
        service.changePassword(username, req.getOldPassword(), req.getNewPassword(), clientIp(http));
        return ApiResponse.ok(Map.of("changed", true));
    }

    /** 退出登录：自增 tokenVersion，当前及该账号其他已签发 token 立即失效。 */
    @PostMapping("/logout")
    public ApiResponse<?> logout(HttpServletRequest http) {
        String username = AdminAuthInterceptor.usernameOf(http);
        if (username == null) {
            throw new AdminApiException(401, "未登录或登录已过期");
        }
        service.logout(username, clientIp(http));
        return ApiResponse.ok(Map.of("loggedOut", true));
    }

    /** 取客户端 IP（代理场景取 X-Forwarded-For 首段）。 */
    public static String clientIp(HttpServletRequest request) {
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        String real = request.getHeader("X-Real-IP");
        if (real != null && !real.isBlank()) {
            return real.trim();
        }
        return request.getRemoteAddr();
    }
}

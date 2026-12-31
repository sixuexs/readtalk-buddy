package com.backend.admin.security;

import com.backend.admin.document.AdminUserDocument;
import com.backend.admin.repository.AdminUserRepository;
import com.backend.model.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Map;
import java.util.Optional;

/**
 * /api/admin/** 鉴权拦截器（login 与 OPTIONS 预检放行）。
 *
 * <p>校验：Bearer token 签名/有效期 → 管理员账号存在且启用 → token 内 tokenVersion 与账号一致
 * （登出 / 改密 / 停用 / 重置密码后旧 token 立即失效）。
 * 失败时按项目约定返回 HTTP 200 + {code:401, data:{message}}；
 * 成功时把用户名放入 request attribute {@link #ATTR_USERNAME}。
 */
@Component
public class AdminAuthInterceptor implements HandlerInterceptor {

    public static final String ATTR_USERNAME = "adminUsername";
    private static final String LOGIN_PATH = "/api/admin/auth/login";

    private final AdminTokenService tokenService;
    private final AdminUserRepository adminUserRepo;
    private final ObjectMapper mapper = new ObjectMapper();

    public AdminAuthInterceptor(AdminTokenService tokenService, AdminUserRepository adminUserRepo) {
        this.tokenService = tokenService;
        this.adminUserRepo = adminUserRepo;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        if (LOGIN_PATH.equals(request.getRequestURI())) {
            return true;
        }
        String username = resolveUsername(request);
        if (username == null) {
            reject(response);
            return false;
        }
        request.setAttribute(ATTR_USERNAME, username);
        return true;
    }

    private String resolveUsername(HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) {
            return null;
        }
        Optional<AdminTokenService.Claims> claims = tokenService.verifyClaims(auth.substring(7).trim());
        if (claims.isEmpty()) {
            return null;
        }
        AdminTokenService.Claims c = claims.get();
        AdminUserDocument account = adminUserRepo.findByUsername(c.username()).orElse(null);
        if (account == null || !account.isEnabled() || account.getTokenVersion() != c.tokenVersion()) {
            return null;
        }
        return c.username();
    }

    private void reject(HttpServletResponse response) throws Exception {
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType("application/json;charset=UTF-8");
        response.getOutputStream().write(mapper.writeValueAsBytes(
                new ApiResponse<>(401, Map.of("message", "未登录或登录已过期"))));
    }

    /** 控制器取当前登录名（拦截器已保证非空）。 */
    public static String usernameOf(HttpServletRequest request) {
        Object v = request.getAttribute(ATTR_USERNAME);
        return v == null ? null : v.toString();
    }
}

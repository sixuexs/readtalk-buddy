package com.backend.admin.security;

import com.backend.model.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;

/**
 * /api/admin/** 鉴权拦截器（login 与 OPTIONS 预检放行）。
 *
 * <p>失败时按项目约定返回 HTTP 200 + {code:401, data:{message}}；
 * 成功时把用户名放入 request attribute {@link #ATTR_USERNAME}。
 */
@Component
public class AdminAuthInterceptor implements HandlerInterceptor {

    public static final String ATTR_USERNAME = "adminUsername";
    private static final String LOGIN_PATH = "/api/admin/auth/login";

    private final AdminTokenService tokenService;
    private final ObjectMapper mapper = new ObjectMapper();

    public AdminAuthInterceptor(AdminTokenService tokenService) {
        this.tokenService = tokenService;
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
        Optional<String> username = resolveUsername(request);
        if (username.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_OK);
            response.setContentType("application/json;charset=UTF-8");
            response.getOutputStream().write(mapper.writeValueAsBytes(
                    new ApiResponse<>(401, Map.of("message", "未登录或登录已过期"))));
            return false;
        }
        request.setAttribute(ATTR_USERNAME, username.get());
        return true;
    }

    private Optional<String> resolveUsername(HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) {
            return Optional.empty();
        }
        return tokenService.verify(auth.substring(7).trim());
    }

    /** 控制器取当前登录名（拦截器已保证非空）。 */
    public static String usernameOf(HttpServletRequest request) {
        Object v = request.getAttribute(ATTR_USERNAME);
        return v == null ? null : v.toString();
    }
}

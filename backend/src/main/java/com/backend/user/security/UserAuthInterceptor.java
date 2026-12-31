package com.backend.user.security;

import com.backend.model.ApiResponse;
import com.backend.user.UserContext;
import com.backend.user.document.UserAccountDocument;
import com.backend.user.repository.UserAccountRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Map;
import java.util.Optional;

/**
 * 用户端 /api/** 鉴权拦截器（/api/auth 登录注册、/api/admin/**、/api/demo/** 放行）。
 *
 * <p>校验：Bearer token 签名/有效期 → 账号存在且启用 → tokenVersion 一致（登出/改密后旧 token 失效）。
 * 失败按项目约定返回 HTTP 200 + {code:401, data:{message}}；成功后写入 {@link UserContext}
 * 及 request attribute，请求结束清理 ThreadLocal。
 */
@Component
public class UserAuthInterceptor implements HandlerInterceptor {

    public static final String ATTR_USER_ID = "authUserId";

    private final UserTokenService tokenService;
    private final UserAccountRepository userAccountRepo;
    private final ObjectMapper mapper = new ObjectMapper();

    public UserAuthInterceptor(UserTokenService tokenService, UserAccountRepository userAccountRepo) {
        this.tokenService = tokenService;
        this.userAccountRepo = userAccountRepo;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        Optional<UserTokenService.Claims> claims = resolveClaims(request);
        if (claims.isEmpty()) {
            reject(response);
            return false;
        }
        UserTokenService.Claims c = claims.get();
        UserAccountDocument account = userAccountRepo.findById(c.userId()).orElse(null);
        if (account == null || !account.isEnabled() || account.getTokenVersion() != c.tokenVersion()) {
            reject(response);
            return false;
        }
        UserContext.set(account.getId());
        request.setAttribute(ATTR_USER_ID, account.getId());
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        UserContext.clear();
    }

    private Optional<UserTokenService.Claims> resolveClaims(HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) {
            return Optional.empty();
        }
        return tokenService.verify(auth.substring(7).trim());
    }

    private void reject(HttpServletResponse response) throws Exception {
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType("application/json;charset=UTF-8");
        response.getOutputStream().write(mapper.writeValueAsBytes(
                new ApiResponse<>(401, Map.of("message", "未登录或登录已过期"))));
    }

    /** 控制器取当前登录用户 ID（拦截器已保证非空）。 */
    public static Long userIdOf(HttpServletRequest request) {
        Object v = request.getAttribute(ATTR_USER_ID);
        if (v instanceof Long l) {
            return l;
        }
        if (v instanceof Number n) {
            return n.longValue();
        }
        return null;
    }
}

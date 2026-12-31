package com.backend.admin.security;

import com.backend.admin.document.AdminUserDocument;
import com.backend.admin.repository.AdminUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 鉴权拦截器单元测试：放行 login/OPTIONS，拒绝缺失/过期/非法 token，以及停用账号与 tokenVersion 失效。
 */
class AdminAuthInterceptorTest {

    private final AdminTokenService tokens = new AdminTokenService("interceptor-secret", 12);
    private final AdminUserRepository adminRepo = mock(AdminUserRepository.class);
    private final AdminAuthInterceptor interceptor = new AdminAuthInterceptor(tokens, adminRepo);

    @BeforeEach
    void stubAdmin() {
        when(adminRepo.findByUsername("admin")).thenReturn(Optional.of(admin(0, true)));
    }

    private static AdminUserDocument admin(int tokenVersion, boolean enabled) {
        AdminUserDocument u = new AdminUserDocument();
        u.setUsername("admin");
        u.setEnabled(enabled);
        u.setTokenVersion(tokenVersion);
        return u;
    }

    private MockHttpServletRequest request(String method, String uri) {
        MockHttpServletRequest req = new MockHttpServletRequest(method, uri);
        req.setRequestURI(uri);
        return req;
    }

    @Test
    void validTokenPassesAndSetsAttribute() throws Exception {
        MockHttpServletRequest req = request("GET", "/api/admin/dashboard/overview");
        req.addHeader("Authorization", "Bearer " + tokens.issue("admin").token());
        MockHttpServletResponse resp = new MockHttpServletResponse();
        assertTrue(interceptor.preHandle(req, resp, new Object()));
        assertEquals("admin", req.getAttribute(AdminAuthInterceptor.ATTR_USERNAME));
    }

    @Test
    void missingTokenRejectedWith401Body() throws Exception {
        MockHttpServletRequest req = request("GET", "/api/admin/contacts");
        MockHttpServletResponse resp = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(req, resp, new Object()));
        assertEquals(200, resp.getStatus());
        String body = resp.getContentAsString();
        assertTrue(body.contains("\"code\":401"));
        assertTrue(body.contains("未登录"));
    }

    @Test
    void expiredTokenRejected() throws Exception {
        MockHttpServletRequest req = request("GET", "/api/admin/contacts");
        req.addHeader("Authorization", "Bearer " + tokens.issue("admin", -10).token());
        assertFalse(interceptor.preHandle(req, new MockHttpServletResponse(), new Object()));
    }

    @Test
    void nonBearerSchemeRejected() throws Exception {
        MockHttpServletRequest req = request("GET", "/api/admin/contacts");
        req.addHeader("Authorization", "Basic abc");
        assertFalse(interceptor.preHandle(req, new MockHttpServletResponse(), new Object()));
    }

    @Test
    void loginPathBypassed() throws Exception {
        MockHttpServletRequest req = request("POST", "/api/admin/auth/login");
        assertTrue(interceptor.preHandle(req, new MockHttpServletResponse(), new Object()));
    }

    @Test
    void optionsPreflightBypassed() throws Exception {
        MockHttpServletRequest req = request("OPTIONS", "/api/admin/contacts");
        assertTrue(interceptor.preHandle(req, new MockHttpServletResponse(), new Object()));
    }

    @Test
    void tokenVersionMismatchRejectedAfterLogoutOrReset() throws Exception {
        // 账号 tokenVersion 已自增（登出/改密/重置/停用），旧 token（v=0）立即失效
        when(adminRepo.findByUsername("admin")).thenReturn(Optional.of(admin(1, true)));
        MockHttpServletRequest req = request("GET", "/api/admin/dashboard/overview");
        req.addHeader("Authorization", "Bearer " + tokens.issueWithVersion("admin", 0).token());
        MockHttpServletResponse resp = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(req, resp, new Object()));
        assertTrue(resp.getContentAsString().contains("\"code\":401"));

        // 重新签发携带新版本的 token 可通过
        MockHttpServletRequest fresh = request("GET", "/api/admin/dashboard/overview");
        fresh.addHeader("Authorization", "Bearer " + tokens.issueWithVersion("admin", 1).token());
        assertTrue(interceptor.preHandle(fresh, new MockHttpServletResponse(), new Object()));
    }

    @Test
    void disabledAdminRejected() throws Exception {
        when(adminRepo.findByUsername("admin")).thenReturn(Optional.of(admin(0, false)));
        MockHttpServletRequest req = request("GET", "/api/admin/dashboard/overview");
        req.addHeader("Authorization", "Bearer " + tokens.issue("admin").token());
        assertFalse(interceptor.preHandle(req, new MockHttpServletResponse(), new Object()));
    }

    @Test
    void deletedAdminRejected() throws Exception {
        when(adminRepo.findByUsername("admin")).thenReturn(Optional.empty());
        MockHttpServletRequest req = request("GET", "/api/admin/dashboard/overview");
        req.addHeader("Authorization", "Bearer " + tokens.issue("admin").token());
        assertFalse(interceptor.preHandle(req, new MockHttpServletResponse(), new Object()));
    }
}

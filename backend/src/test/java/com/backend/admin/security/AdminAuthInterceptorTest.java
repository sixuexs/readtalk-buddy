package com.backend.admin.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 鉴权拦截器单元测试：放行 login/OPTIONS，拒绝缺失/过期/非法 token。
 */
class AdminAuthInterceptorTest {

    private final AdminTokenService tokens = new AdminTokenService("interceptor-secret", 12);
    private final AdminAuthInterceptor interceptor = new AdminAuthInterceptor(tokens);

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
}

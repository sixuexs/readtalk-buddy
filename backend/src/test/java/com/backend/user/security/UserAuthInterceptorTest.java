package com.backend.user.security;

import com.backend.user.UserContext;
import com.backend.user.document.UserAccountDocument;
import com.backend.user.repository.UserAccountRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * 用户鉴权拦截器单测：有效 token 通过并写入上下文；缺失/过期/停用/版本失配拒绝。
 */
class UserAuthInterceptorTest {

    private final UserTokenService tokens = new UserTokenService("interceptor-secret", 168);
    private UserAccountRepository repo;
    private UserAuthInterceptor interceptor;

    @BeforeEach
    void setUp() {
        repo = mock(UserAccountRepository.class);
        interceptor = new UserAuthInterceptor(tokens, repo);
        UserContext.clear();
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    private UserAccountDocument account(long id, boolean enabled, int version) {
        UserAccountDocument a = new UserAccountDocument();
        a.setId(id);
        a.setUsername("u" + id);
        a.setEnabled(enabled);
        a.setTokenVersion(version);
        return a;
    }

    private MockHttpServletRequest request(String method, String uri, String authHeader) {
        MockHttpServletRequest req = new MockHttpServletRequest(method, uri);
        req.setRequestURI(uri);
        if (authHeader != null) {
            req.addHeader("Authorization", authHeader);
        }
        return req;
    }

    @Test
    void validTokenPassesAndSetsContext() throws Exception {
        when(repo.findById(1L)).thenReturn(Optional.of(account(1L, true, 2)));
        MockHttpServletRequest req = request("GET", "/api/user/profile",
                "Bearer " + tokens.issue(1L, 2).token());
        MockHttpServletResponse resp = new MockHttpServletResponse();

        assertTrue(interceptor.preHandle(req, resp, new Object()));
        assertEquals(1L, UserContext.currentUserId());
        assertEquals(1L, UserAuthInterceptor.userIdOf(req));

        interceptor.afterCompletion(req, resp, new Object(), null);
        assertNull(UserContext.currentUserIdOrNull(), "请求结束后应清理上下文");
    }

    @Test
    void missingTokenRejectedWith401Body() throws Exception {
        MockHttpServletRequest req = request("GET", "/api/user/profile", null);
        MockHttpServletResponse resp = new MockHttpServletResponse();
        assertFalse(interceptor.preHandle(req, resp, new Object()));
        assertEquals(200, resp.getStatus());
        String body = resp.getContentAsString();
        assertTrue(body.contains("\"code\":401"));
        assertTrue(body.contains("未登录"));
    }

    @Test
    void expiredTokenRejected() throws Exception {
        when(repo.findById(1L)).thenReturn(Optional.of(account(1L, true, 0)));
        MockHttpServletRequest req = request("GET", "/api/user/profile",
                "Bearer " + tokens.issue(1L, 0, -10).token());
        assertFalse(interceptor.preHandle(req, new MockHttpServletResponse(), new Object()));
    }

    @Test
    void disabledAccountRejected() throws Exception {
        when(repo.findById(1L)).thenReturn(Optional.of(account(1L, false, 0)));
        MockHttpServletRequest req = request("GET", "/api/user/profile",
                "Bearer " + tokens.issue(1L, 0).token());
        assertFalse(interceptor.preHandle(req, new MockHttpServletResponse(), new Object()));
    }

    @Test
    void tokenVersionMismatchRejected() throws Exception {
        when(repo.findById(1L)).thenReturn(Optional.of(account(1L, true, 5)));
        MockHttpServletRequest req = request("GET", "/api/user/profile",
                "Bearer " + tokens.issue(1L, 4).token());
        assertFalse(interceptor.preHandle(req, new MockHttpServletResponse(), new Object()));
    }

    @Test
    void unknownAccountRejected() throws Exception {
        when(repo.findById(9L)).thenReturn(Optional.empty());
        MockHttpServletRequest req = request("GET", "/api/user/profile",
                "Bearer " + tokens.issue(9L, 0).token());
        assertFalse(interceptor.preHandle(req, new MockHttpServletResponse(), new Object()));
    }

    @Test
    void nonBearerSchemeRejected() throws Exception {
        MockHttpServletRequest req = request("GET", "/api/user/profile", "Basic abc");
        assertFalse(interceptor.preHandle(req, new MockHttpServletResponse(), new Object()));
    }

    @Test
    void optionsPreflightBypassed() throws Exception {
        MockHttpServletRequest req = request("OPTIONS", "/api/user/profile", null);
        assertTrue(interceptor.preHandle(req, new MockHttpServletResponse(), new Object()));
    }
}

package com.backend.admin.service;

import com.backend.admin.document.AdminUserDocument;
import com.backend.admin.model.AdminApiException;
import com.backend.admin.model.LoginResult;
import com.backend.admin.repository.AdminUserRepository;
import com.backend.admin.security.AdminTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 认证服务纯单元测试（Mockito）：登录/锁定/改密/默认账号引导。
 */
class AdminAuthServiceTest {

    private AdminUserRepository userRepo;
    private AdminAuditService audit;
    private AdminAuthService service;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @BeforeEach
    void setUp() {
        userRepo = mock(AdminUserRepository.class);
        audit = mock(AdminAuditService.class);
        service = new AdminAuthService(userRepo, audit, new AdminTokenService("test-secret", 12));
    }

    private AdminUserDocument user(String username, String rawPassword) {
        AdminUserDocument u = new AdminUserDocument();
        u.setUsername(username);
        u.setPasswordHash(encoder.encode(rawPassword));
        return u;
    }

    @Test
    void loginSuccess() {
        when(userRepo.findByUsername("admin")).thenReturn(Optional.of(user("admin", "admin123")));
        LoginResult result = service.login("admin", "admin123", "127.0.0.1");
        assertEquals("admin", result.getUsername());
        assertNotNull(result.getToken());
        assertTrue(result.getExpiresAt() > System.currentTimeMillis());
        verify(audit).record(eq("admin"), eq("login"), eq("admin_user"), eq("admin"), isNull(), eq("127.0.0.1"));
    }

    @Test
    void loginWrongPassword() {
        when(userRepo.findByUsername("admin")).thenReturn(Optional.of(user("admin", "admin123")));
        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.login("admin", "wrong", "127.0.0.1"));
        assertEquals(401, e.getCode());
        verify(audit).record(eq("admin"), eq("login_failed"), any(), any(), any(), any());
    }

    @Test
    void loginUnknownUser() {
        when(userRepo.findByUsername("ghost")).thenReturn(Optional.empty());
        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.login("ghost", "x", "127.0.0.1"));
        assertEquals(401, e.getCode());
    }

    @Test
    void loginBlankInput() {
        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.login("", "", "127.0.0.1"));
        assertEquals(400, e.getCode());
    }

    @Test
    void lockoutAfterFiveFailures() {
        when(userRepo.findByUsername("admin")).thenReturn(Optional.of(user("admin", "admin123")));
        for (int i = 0; i < 5; i++) {
            assertThrows(AdminApiException.class, () -> service.login("admin", "wrong", "ip"));
        }
        // 第 6 次即使密码正确也被锁定
        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.login("admin", "admin123", "ip"));
        assertEquals(429, e.getCode());
    }

    @Test
    void changePasswordSuccess() {
        AdminUserDocument u = user("admin", "old-pass-123");
        when(userRepo.findByUsername("admin")).thenReturn(Optional.of(u));
        service.changePassword("admin", "old-pass-123", "new-pass-456", "ip");
        ArgumentCaptor<AdminUserDocument> captor = ArgumentCaptor.forClass(AdminUserDocument.class);
        verify(userRepo).save(captor.capture());
        assertTrue(encoder.matches("new-pass-456", captor.getValue().getPasswordHash()));
        verify(audit).record(eq("admin"), eq("password_change"), any(), any(), any(), eq("ip"));
    }

    @Test
    void changePasswordWrongOld() {
        when(userRepo.findByUsername("admin")).thenReturn(Optional.of(user("admin", "old-pass-123")));
        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.changePassword("admin", "bad", "new-pass-456", "ip"));
        assertEquals(400, e.getCode());
        verify(userRepo, never()).save(any());
    }

    @Test
    void changePasswordTooShort() {
        when(userRepo.findByUsername("admin")).thenReturn(Optional.of(user("admin", "old-pass-123")));
        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.changePassword("admin", "old-pass-123", "short", "ip"));
        assertEquals(400, e.getCode());
    }

    @Test
    void bootstrapCreatesOnlyWhenEmpty() {
        when(userRepo.count()).thenReturn(0L);
        service.createDefaultAccountIfAbsent("admin", "admin123");
        ArgumentCaptor<AdminUserDocument> captor = ArgumentCaptor.forClass(AdminUserDocument.class);
        verify(userRepo).save(captor.capture());
        assertEquals("admin", captor.getValue().getUsername());
        assertTrue(encoder.matches("admin123", captor.getValue().getPasswordHash()));

        reset(userRepo);
        when(userRepo.count()).thenReturn(1L);
        service.createDefaultAccountIfAbsent("admin", "admin123");
        verify(userRepo, never()).save(any());
    }

    @Test
    void disabledAdminCannotLogin() {
        AdminUserDocument u = user("admin", "admin123");
        u.setEnabled(false);
        when(userRepo.findByUsername("admin")).thenReturn(Optional.of(u));
        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.login("admin", "admin123", "ip"));
        assertEquals(403, e.getCode());
        verify(userRepo, never()).save(any());
        verify(audit).record(eq("admin"), eq("login_failed"), any(), any(), eq("disabled"), eq("ip"));
    }

    @Test
    void loginUpdatesLastLoginAndSaves() {
        AdminUserDocument u = user("admin", "admin123");
        when(userRepo.findByUsername("admin")).thenReturn(Optional.of(u));
        service.login("admin", "admin123", "ip");
        assertNotNull(u.getLastLoginAt());
        verify(userRepo).save(u);
    }

    @Test
    void logoutBumpsTokenVersionAndAudits() {
        AdminUserDocument u = user("admin", "admin123");
        u.setTokenVersion(2);
        when(userRepo.findByUsername("admin")).thenReturn(Optional.of(u));
        service.logout("admin", "ip");
        assertEquals(3, u.getTokenVersion());
        verify(userRepo).save(u);
        verify(audit).record("admin", "logout", "admin_user", "admin", null, "ip");
    }

    @Test
    void logoutUnknownUserIsNoop() {
        when(userRepo.findByUsername("ghost")).thenReturn(Optional.empty());
        assertDoesNotThrow(() -> service.logout("ghost", "ip"));
        verify(userRepo, never()).save(any());
    }

    @Test
    void changePasswordBumpsTokenVersion() {
        AdminUserDocument u = user("admin", "old-pass-123");
        u.setTokenVersion(1);
        when(userRepo.findByUsername("admin")).thenReturn(Optional.of(u));
        service.changePassword("admin", "old-pass-123", "new-pass-456", "ip");
        assertEquals(2, u.getTokenVersion());
    }
}

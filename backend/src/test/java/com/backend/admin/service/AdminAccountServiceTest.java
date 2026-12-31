package com.backend.admin.service;

import com.backend.admin.document.AdminUserDocument;
import com.backend.admin.model.AdminAccountRow;
import com.backend.admin.model.AdminApiException;
import com.backend.admin.repository.AdminUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * 管理员账号管理单测（Mockito）：列表 self 标记、新增校验、停用/重置密码吊销 tokenVersion 与守卫。
 */
class AdminAccountServiceTest {

    private AdminUserRepository adminRepo;
    private AdminAuditService audit;
    private AdminAccountService service;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @BeforeEach
    void setUp() {
        adminRepo = mock(AdminUserRepository.class);
        audit = mock(AdminAuditService.class);
        service = new AdminAccountService(adminRepo, audit);
    }

    private static AdminUserDocument admin(String id, String username, boolean enabled, int version, LocalDateTime createdAt) {
        AdminUserDocument u = new AdminUserDocument();
        u.setId(id);
        u.setUsername(username);
        u.setEnabled(enabled);
        u.setTokenVersion(version);
        u.setCreatedAt(createdAt);
        return u;
    }

    @Test
    void listMarksSelfAndSortsByCreatedAt() {
        AdminUserDocument admin = admin("1", "admin", true, 0, LocalDateTime.now().minusDays(2));
        AdminUserDocument op = admin("2", "ops", true, 0, LocalDateTime.now().minusDays(1));
        when(adminRepo.findAll()).thenReturn(List.of(op, admin));

        List<AdminAccountRow> rows = service.list("admin");

        assertEquals(List.of("admin", "ops"), rows.stream().map(AdminAccountRow::getUsername).toList());
        assertTrue(rows.get(0).isSelf());
        assertFalse(rows.get(1).isSelf());
        assertEquals("admin", rows.get(0).getRole());
    }

    @Test
    void createValidatesAndPersists() {
        when(adminRepo.findByUsername("ops_1")).thenReturn(Optional.empty());
        when(adminRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        AdminAccountRow row = service.create("admin", " ops_1 ", "secret-123", "ip");

        ArgumentCaptor<AdminUserDocument> cap = ArgumentCaptor.forClass(AdminUserDocument.class);
        verify(adminRepo).save(cap.capture());
        AdminUserDocument saved = cap.getValue();
        assertEquals("ops_1", saved.getUsername());
        assertTrue(saved.isEnabled());
        assertEquals("admin", saved.getRole());
        assertEquals(0, saved.getTokenVersion());
        assertTrue(encoder.matches("secret-123", saved.getPasswordHash()));
        assertEquals("ops_1", row.getUsername());
        assertFalse(row.isSelf());
        verify(audit).record("admin", "admin_create", "admin_user", "ops_1", null, "ip");
    }

    @Test
    void createRejectsInvalidUsernameShortPasswordAndDuplicate() {
        AdminApiException badName = assertThrows(AdminApiException.class,
                () -> service.create("admin", "a!", "secret-123", "ip"));
        assertEquals(400, badName.getCode());
        AdminApiException shortPwd = assertThrows(AdminApiException.class,
                () -> service.create("admin", "ops_1", "short", "ip"));
        assertEquals(400, shortPwd.getCode());
        AdminApiException longPwd = assertThrows(AdminApiException.class,
                () -> service.create("admin", "ops_1", "x".repeat(65), "ip"));
        assertEquals(400, longPwd.getCode());

        when(adminRepo.findByUsername("admin")).thenReturn(Optional.of(admin("1", "admin", true, 0, null)));
        AdminApiException dup = assertThrows(AdminApiException.class,
                () -> service.create("admin", "admin", "secret-123", "ip"));
        assertEquals(409, dup.getCode());
        verify(adminRepo, never()).save(any());
    }

    @Test
    void disableSelfRejected() {
        AdminUserDocument self = admin("1", "admin", true, 0, null);
        when(adminRepo.findById("1")).thenReturn(Optional.of(self));
        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.setEnabled("admin", "1", false, "ip"));
        assertEquals(400, e.getCode());
        assertTrue(self.isEnabled());
        assertEquals(0, self.getTokenVersion());
        verify(adminRepo, never()).save(any());
    }

    @Test
    void disableLastEnabledAdminRejected() {
        AdminUserDocument target = admin("2", "ops", true, 0, null);
        AdminUserDocument disabledAdmin = admin("1", "admin", false, 1, null);
        when(adminRepo.findById("2")).thenReturn(Optional.of(target));
        when(adminRepo.findAll()).thenReturn(List.of(disabledAdmin, target));
        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.setEnabled("admin", "2", false, "ip"));
        assertEquals(400, e.getCode());
        verify(adminRepo, never()).save(any());
    }

    @Test
    void disableBumpsTokenVersionAndEnableDoesNot() {
        AdminUserDocument target = admin("2", "ops", true, 4, null);
        when(adminRepo.findById("2")).thenReturn(Optional.of(target));
        when(adminRepo.findAll()).thenReturn(List.of(target, admin("1", "admin", true, 0, null)));

        service.setEnabled("admin", "2", false, "ip");
        assertFalse(target.isEnabled());
        assertEquals(5, target.getTokenVersion());
        verify(adminRepo).save(target);
        verify(audit).record("admin", "admin_disable", "admin_user", "ops", "enabled=false", "ip");

        service.setEnabled("admin", "2", true, "ip");
        assertTrue(target.isEnabled());
        assertEquals(5, target.getTokenVersion(), "启用不改变 tokenVersion");
        verify(audit).record("admin", "admin_enable", "admin_user", "ops", "enabled=true", "ip");
    }

    @Test
    void resetPasswordRejectsSelfAndBumpsVersionForOthers() {
        AdminUserDocument self = admin("1", "admin", true, 0, null);
        when(adminRepo.findById("1")).thenReturn(Optional.of(self));
        AdminApiException selfErr = assertThrows(AdminApiException.class,
                () -> service.resetPassword("admin", "1", "new-pass-123", "ip"));
        assertEquals(400, selfErr.getCode());

        AdminUserDocument target = admin("2", "ops", true, 3, null);
        target.setPasswordHash(encoder.encode("old-pass-123"));
        when(adminRepo.findById("2")).thenReturn(Optional.of(target));
        AdminApiException shortErr = assertThrows(AdminApiException.class,
                () -> service.resetPassword("admin", "2", "short", "ip"));
        assertEquals(400, shortErr.getCode());
        assertEquals(3, target.getTokenVersion());

        service.resetPassword("admin", "2", "new-pass-123", "ip");
        assertTrue(encoder.matches("new-pass-123", target.getPasswordHash()));
        assertEquals(4, target.getTokenVersion());
        verify(adminRepo).save(target);
        verify(audit).record("admin", "admin_password_reset", "admin_user", "ops", null, "ip");
    }

    @Test
    void unknownAdminReturns404() {
        when(adminRepo.findById("nope")).thenReturn(Optional.empty());
        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.setEnabled("admin", "nope", false, "ip"));
        assertEquals(404, e.getCode());
        verify(audit, never()).record(any(), any(), any(), any(), any(), any());
    }
}

package com.backend.admin.service;

import com.backend.admin.model.AdminApiException;
import com.backend.admin.model.AdminUserRow;
import com.backend.admin.model.PageResult;
import com.backend.document.ConversationDocument;
import com.backend.document.UserProfileDocument;
import com.backend.repository.ConversationRepository;
import com.backend.repository.UserProfileRepository;
import com.backend.user.document.UserAccountDocument;
import com.backend.user.repository.UserAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 后台用户管理服务单测（Mockito 隔离 Mongo）。
 */
class AdminUserServiceTest {

    private UserAccountRepository userRepo;
    private ConversationRepository conversationRepo;
    private UserProfileRepository profileRepo;
    private AdminAuditService auditService;
    private AdminUserService service;

    @BeforeEach
    void setUp() {
        userRepo = mock(UserAccountRepository.class);
        conversationRepo = mock(ConversationRepository.class);
        profileRepo = mock(UserProfileRepository.class);
        auditService = mock(AdminAuditService.class);
        service = new AdminUserService(userRepo, conversationRepo, profileRepo, auditService);

        when(conversationRepo.findAll()).thenReturn(List.of());
        when(profileRepo.findAll()).thenReturn(List.of());
    }

    private UserAccountDocument user(long id, String username, String nickname, boolean enabled) {
        UserAccountDocument u = new UserAccountDocument();
        u.setId(id);
        u.setUsername(username);
        u.setNickname(nickname);
        u.setEnabled(enabled);
        u.setTokenVersion(2);
        u.setCreatedAt(LocalDateTime.of(2026, 12, 1, 10, 0).plusDays(id));
        u.setUpdatedAt(u.getCreatedAt());
        return u;
    }

    private ConversationDocument conv(long userId, Integer score) {
        ConversationDocument c = new ConversationDocument();
        c.setId("s-" + userId + "-" + score);
        c.setUserId(userId);
        c.setScore(score);
        return c;
    }

    @Test
    void queryFiltersByKeywordAndEnabledWithCounts() {
        UserAccountDocument demo = user(1L, "demo", "示例用户", true);
        UserAccountDocument alice = user(2L, "alice", "爱丽丝", true);
        UserAccountDocument bob = user(3L, "bob", "鲍勃", false);
        when(userRepo.findAll()).thenReturn(List.of(demo, alice, bob));
        when(conversationRepo.findAll()).thenReturn(List.of(
                conv(2L, 80), conv(2L, 90), conv(2L, null), conv(1L, 60)));
        UserProfileDocument profile = new UserProfileDocument();
        profile.setUserId(2L);
        profile.setOverallScore(77);
        when(profileRepo.findAll()).thenReturn(List.of(profile));

        PageResult<AdminUserRow> page = service.query(1, 20, "ALI", true);

        assertEquals(1, page.getTotal());
        AdminUserRow row = page.getList().get(0);
        assertAll(
                () -> assertEquals(2L, row.getId()),
                () -> assertEquals("alice", row.getUsername()),
                () -> assertEquals("爱丽丝", row.getNickname()),
                () -> assertTrue(row.isEnabled()),
                () -> assertEquals(3L, row.getConversationsTotal()),
                () -> assertEquals(2L, row.getConversationsScored()),
                () -> assertEquals(77, row.getOverallScore()));
    }

    @Test
    void queryPaginatesAndSortsByCreatedAtDesc() {
        when(userRepo.findAll()).thenReturn(List.of(
                user(1L, "demo", "示例", true),
                user(2L, "u2", "二号", true),
                user(3L, "u3", "三号", true)));

        PageResult<AdminUserRow> page = service.query(1, 2, null, null);

        assertEquals(3, page.getTotal());
        assertEquals(2, page.getList().size());
        assertEquals("u3", page.getList().get(0).getUsername());
        assertEquals("u2", page.getList().get(1).getUsername());
    }

    @Test
    void queryCountsLegacyNullOwnerUnderDemoUser() {
        when(userRepo.findAll()).thenReturn(List.of(user(1L, "demo", "示例", true)));
        when(conversationRepo.findAll()).thenReturn(List.of(conv(1L, 60), convWithNullOwner()));

        AdminUserRow row = service.query(1, 20, "demo", null).getList().get(0);

        assertEquals(2L, row.getConversationsTotal());
        assertEquals(2L, row.getConversationsScored());
    }

    private ConversationDocument convWithNullOwner() {
        ConversationDocument c = new ConversationDocument();
        c.setId("legacy");
        c.setUserId(null);
        c.setScore(70);
        return c;
    }

    @Test
    void detailReturnsUserAndProfileOrThrows404() {
        UserAccountDocument alice = user(2L, "alice", "爱丽丝", true);
        when(userRepo.findById(2L)).thenReturn(Optional.of(alice));
        UserProfileDocument profile = new UserProfileDocument();
        profile.setUserId(2L);
        profile.setOverallScore(88);
        when(profileRepo.findAll()).thenReturn(List.of(profile));

        Map<String, Object> detail = service.detail(2L);

        assertEquals("alice", ((AdminUserRow) detail.get("user")).getUsername());
        assertEquals(88, ((UserProfileDocument) detail.get("profile")).getOverallScore());

        when(userRepo.findById(99L)).thenReturn(Optional.empty());
        AdminApiException ex = assertThrows(AdminApiException.class, () -> service.detail(99L));
        assertEquals(404, ex.getCode());
    }

    @Test
    void disableIncrementsTokenVersionSavesAndAudits() {
        UserAccountDocument alice = user(2L, "alice", "爱丽丝", true);
        when(userRepo.findById(2L)).thenReturn(Optional.of(alice));

        AdminUserRow row = service.setEnabled(2L, false, "admin", "1.2.3.4");

        assertFalse(alice.isEnabled());
        assertEquals(3, alice.getTokenVersion());
        assertFalse(row.isEnabled());
        verify(userRepo).save(alice);
        verify(auditService).record("admin", "user_disable", "user", "2", "enabled=false", "1.2.3.4");
    }

    @Test
    void enableDoesNotChangeTokenVersionAndIsIdempotent() {
        UserAccountDocument bob = user(3L, "bob", "鲍勃", false);
        when(userRepo.findById(3L)).thenReturn(Optional.of(bob));

        service.setEnabled(3L, true, "admin", "1.2.3.4");

        assertTrue(bob.isEnabled());
        assertEquals(2, bob.getTokenVersion());
        verify(auditService).record("admin", "user_enable", "user", "3", "enabled=true", "1.2.3.4");

        // 已处于启用状态：不重复保存与审计
        reset(userRepo, auditService);
        when(userRepo.findById(3L)).thenReturn(Optional.of(bob));
        service.setEnabled(3L, true, "admin", "1.2.3.4");
        verify(userRepo, never()).save(any());
        verifyNoInteractions(auditService);
    }

    @Test
    void setEnabledUnknownUserThrows404() {
        when(userRepo.findById(404L)).thenReturn(Optional.empty());
        AdminApiException ex = assertThrows(AdminApiException.class,
                () -> service.setEnabled(404L, false, "admin", "ip"));
        assertEquals(404, ex.getCode());
        verifyNoInteractions(auditService);
    }
}

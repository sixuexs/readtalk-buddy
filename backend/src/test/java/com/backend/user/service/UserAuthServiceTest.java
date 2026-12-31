package com.backend.user.service;

import com.backend.analytics.service.UserEventService;
import com.backend.document.UserProfileDocument;
import com.backend.repository.UserProfileRepository;
import com.backend.user.document.UserAccountDocument;
import com.backend.user.model.UserAuthException;
import com.backend.user.repository.UserAccountRepository;
import com.backend.user.security.UserTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 用户注册/登录/登出/改密服务单测（Mockito 隔离 Mongo）。
 */
class UserAuthServiceTest {

    private UserAccountRepository userRepo;
    private UserProfileRepository profileRepo;
    private UserIdGenerator idGenerator;
    private UserTokenService tokens;
    private UserEventService eventService;
    private UserAuthService service;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @BeforeEach
    void setUp() {
        userRepo = mock(UserAccountRepository.class);
        profileRepo = mock(UserProfileRepository.class);
        idGenerator = mock(UserIdGenerator.class);
        tokens = new UserTokenService("auth-service-test-secret", 168);
        eventService = mock(UserEventService.class);
        service = new UserAuthService(userRepo, profileRepo, idGenerator, tokens, eventService);
        when(idGenerator.nextId()).thenReturn(10L);
    }

    private UserAccountDocument existing(String username, String rawPassword, boolean enabled, int version) {
        UserAccountDocument a = new UserAccountDocument();
        a.setId(5L);
        a.setUsername(username);
        a.setPasswordHash(encoder.encode(rawPassword));
        a.setNickname(username);
        a.setEnabled(enabled);
        a.setTokenVersion(version);
        return a;
    }

    @Test
    void registerCreatesAccountAndProfile() {
        when(userRepo.existsByUsername("alice")).thenReturn(false);

        Map<String, Object> data = service.register("alice", "secret1", "爱丽丝");

        assertNotNull(data.get("token"));
        assertTrue((Long) data.get("expiresAt") > System.currentTimeMillis());
        ArgumentCaptor<UserAccountDocument> accCap = ArgumentCaptor.forClass(UserAccountDocument.class);
        verify(userRepo).save(accCap.capture());
        UserAccountDocument saved = accCap.getValue();
        assertEquals(10L, saved.getId());
        assertEquals("alice", saved.getUsername());
        assertEquals("爱丽丝", saved.getNickname());
        assertTrue(saved.isEnabled());
        assertTrue(encoder.matches("secret1", saved.getPasswordHash()), "必须存 BCrypt 哈希");

        ArgumentCaptor<UserProfileDocument> profCap = ArgumentCaptor.forClass(UserProfileDocument.class);
        verify(profileRepo).save(profCap.capture());
        assertEquals(10L, profCap.getValue().getUserId());
        assertEquals("profile-10", profCap.getValue().getId());
        assertEquals("爱丽丝", profCap.getValue().getDisplayName());
    }

    @Test
    void registerRejectsDuplicateUsername() {
        when(userRepo.existsByUsername("bob")).thenReturn(true);
        UserAuthException ex = assertThrows(UserAuthException.class,
                () -> service.register("bob", "secret1", null));
        assertEquals(409, ex.getCode());
        verify(userRepo, never()).save(any());
    }

    @Test
    void registerValidatesUsernameAndPassword() {
        assertEquals(400, assertThrows(UserAuthException.class,
                () -> service.register("ab", "secret1", null)).getCode());
        assertEquals(400, assertThrows(UserAuthException.class,
                () -> service.register("bad name", "secret1", null)).getCode());
        assertEquals(400, assertThrows(UserAuthException.class,
                () -> service.register("alice", "123", null)).getCode());
    }

    @Test
    void loginSuccessIssuesVerifiableToken() {
        when(userRepo.findByUsername("carol")).thenReturn(Optional.of(existing("carol", "secret1", true, 2)));

        Map<String, Object> data = service.login("carol", "secret1");

        String token = (String) data.get("token");
        UserTokenService.Claims claims = tokens.verify(token).orElseThrow();
        assertEquals(5L, claims.userId());
        assertEquals(2, claims.tokenVersion());

        @SuppressWarnings("unchecked")
        Map<String, Object> user = (Map<String, Object>) data.get("user");
        assertEquals(5L, user.get("id"));
        assertEquals("carol", user.get("username"));
        verify(eventService).record(5L, "login", null);
    }

    @Test
    void loginWrongPasswordRejected() {
        when(userRepo.findByUsername("carol")).thenReturn(Optional.of(existing("carol", "secret1", true, 0)));
        UserAuthException ex = assertThrows(UserAuthException.class,
                () -> service.login("carol", "wrong-pwd"));
        assertEquals(401, ex.getCode());
    }

    @Test
    void loginDisabledAccountRejected() {
        when(userRepo.findByUsername("dave")).thenReturn(Optional.of(existing("dave", "secret1", false, 0)));
        UserAuthException ex = assertThrows(UserAuthException.class,
                () -> service.login("dave", "secret1"));
        assertEquals(403, ex.getCode());
    }

    @Test
    void loginLocksAfterFiveFailures() {
        when(userRepo.findByUsername("eve")).thenReturn(Optional.of(existing("eve", "secret1", true, 0)));
        for (int i = 0; i < 5; i++) {
            assertThrows(UserAuthException.class, () -> service.login("eve", "bad-password"));
        }
        UserAuthException locked = assertThrows(UserAuthException.class,
                () -> service.login("eve", "secret1"));
        assertEquals(429, locked.getCode());
    }

    @Test
    void logoutIncrementsTokenVersion() {
        UserAccountDocument acc = existing("frank", "secret1", true, 1);
        when(userRepo.findById(5L)).thenReturn(Optional.of(acc));

        service.logout(5L);

        assertEquals(2, acc.getTokenVersion());
        verify(userRepo).save(acc);
    }

    @Test
    void changePasswordValidatesOldAndRotatesVersion() {
        UserAccountDocument acc = existing("grace", "oldpass", true, 1);
        when(userRepo.findById(5L)).thenReturn(Optional.of(acc));

        assertEquals(400, assertThrows(UserAuthException.class,
                () -> service.changePassword(5L, "wrong-old", "newpass1")).getCode());

        Map<String, Object> data = service.changePassword(5L, "oldpass", "newpass1");
        assertEquals(2, acc.getTokenVersion());
        assertTrue(encoder.matches("newpass1", acc.getPasswordHash()));
        UserTokenService.Claims claims = tokens.verify((String) data.get("token")).orElseThrow();
        assertEquals(2, claims.tokenVersion());
    }
}

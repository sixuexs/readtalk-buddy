package com.backend.notification.service;

import com.backend.notification.document.NotificationDocument;
import com.backend.notification.repository.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class NotificationServiceTest {

    private NotificationRepository repo;
    private NotificationService service;

    @BeforeEach
    void setUp() {
        repo = mock(NotificationRepository.class);
        service = new NotificationService(repo);
    }

    private static NotificationDocument doc(String id, long userId, boolean read) {
        return new NotificationDocument(id, userId, "streak", "连续训练 3 天", "内容", "/pages/plan/plan?seg=growth",
                read, LocalDateTime.now());
    }

    @Test
    void notifyOncePersistsAndSkipsDuplicateIds() {
        when(repo.existsById("streak:6:2026-12-27:3")).thenReturn(false);
        assertTrue(service.notifyOnce("streak:6:2026-12-27:3", 6L, "streak", "连续训练 3 天", "内容", null));

        ArgumentCaptor<NotificationDocument> cap = ArgumentCaptor.forClass(NotificationDocument.class);
        verify(repo).save(cap.capture());
        NotificationDocument saved = cap.getValue();
        assertAll(
                () -> assertEquals("streak:6:2026-12-27:3", saved.getId()),
                () -> assertEquals(6L, saved.getUserId()),
                () -> assertEquals("streak", saved.getType()),
                () -> assertEquals("连续训练 3 天", saved.getTitle()),
                () -> assertFalse(saved.isRead()),
                () -> assertNotNull(saved.getCreatedAt()));

        // 同 id 已存在 → 跳过，不覆盖既有已读状态
        when(repo.existsById("streak:6:2026-12-27:3")).thenReturn(true);
        assertFalse(service.notifyOnce("streak:6:2026-12-27:3", 6L, "streak", "重复标题", "重复内容", null));
        verify(repo, times(1)).save(any());
    }

    @Test
    void notifyOnceSwallowsRepositoryFailureAndRejectsInvalidArgs() {
        when(repo.save(any())).thenThrow(new RuntimeException("mongo down"));
        assertDoesNotThrow(() -> service.notifyOnce("streak:6:x:3", 6L, "streak", "t", "c", null));
        assertFalse(service.notifyOnce(null, 6L, "streak", "t", "c", null));
        assertFalse(service.notifyOnce("id", null, "streak", "t", "c", null));
        verify(repo, never()).existsById(null);
    }

    @Test
    void listReturnsNewestFirstCappedWithUnreadCount() {
        List<NotificationDocument> all = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            all.add(doc("n" + i, 6L, i >= 3));
        }
        when(repo.findByUserIdOrderByCreatedAtDesc(6L)).thenReturn(all);
        when(repo.countByUserIdAndReadFalse(6L)).thenReturn(3L);

        Map<String, Object> res = service.list(6L, 2);

        @SuppressWarnings("unchecked")
        List<NotificationDocument> items = (List<NotificationDocument>) res.get("items");
        assertEquals(2, items.size());
        assertEquals("n0", items.get(0).getId());
        assertEquals(3L, res.get("unread"));
    }

    @Test
    void markReadOnlyOwnMessageAndIdempotent() {
        when(repo.findByIdAndUserId("n1", 7L)).thenReturn(Optional.empty());
        assertFalse(service.markRead(7L, "n1"), "他人/不存在的消息不可标记");
        verify(repo, never()).save(any());

        NotificationDocument unread = doc("n2", 7L, false);
        when(repo.findByIdAndUserId("n2", 7L)).thenReturn(Optional.of(unread));
        assertTrue(service.markRead(7L, "n2"));
        assertTrue(unread.isRead());
        verify(repo, times(1)).save(unread);

        // 已读再次标记不重复写库
        assertTrue(service.markRead(7L, "n2"));
        verify(repo, times(1)).save(unread);
    }

    @Test
    void markAllReadMarksOnlyUnreadAndReturnsCount() {
        NotificationDocument a = doc("a", 7L, false);
        NotificationDocument b = doc("b", 7L, false);
        when(repo.findByUserIdAndReadFalseOrderByCreatedAtDesc(7L)).thenReturn(List.of(a, b));

        assertEquals(2L, service.markAllRead(7L));

        assertTrue(a.isRead());
        assertTrue(b.isRead());
        verify(repo).saveAll(List.of(a, b));

        when(repo.findByUserIdAndReadFalseOrderByCreatedAtDesc(7L)).thenReturn(new ArrayList<>());
        assertEquals(0L, service.markAllRead(7L));
        verify(repo, times(1)).saveAll(any());
    }
}

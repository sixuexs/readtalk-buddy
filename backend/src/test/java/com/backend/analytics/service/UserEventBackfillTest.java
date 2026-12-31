package com.backend.analytics.service;

import com.backend.analytics.UserEventTypes;
import com.backend.analytics.document.UserEventDocument;
import com.backend.analytics.repository.UserEventRepository;
import com.backend.document.ConversationDocument;
import com.backend.repository.ConversationRepository;
import com.backend.user.document.UserAccountDocument;
import com.backend.user.repository.UserAccountRepository;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class UserEventBackfillTest {

    private UserAccountRepository userRepo;
    private ConversationRepository convRepo;
    private UserEventRepository eventRepo;
    private MongoTemplate mongoTemplate;
    private UserEventBackfill backfill;

    @BeforeEach
    void setUp() {
        userRepo = mock(UserAccountRepository.class);
        convRepo = mock(ConversationRepository.class);
        eventRepo = mock(UserEventRepository.class);
        mongoTemplate = mock(MongoTemplate.class);
        backfill = new UserEventBackfill(userRepo, convRepo, eventRepo, mongoTemplate);
        when(mongoTemplate.exists(any(Query.class), eq("analytics_meta"))).thenReturn(false);
    }

    @Test
    void skipsWhenMarkerAlreadyExists() {
        when(mongoTemplate.exists(any(Query.class), eq("analytics_meta"))).thenReturn(true);

        assertEquals(0, backfill.backfillIfNeeded());

        verifyNoInteractions(userRepo, convRepo, eventRepo);
    }

    @Test
    void backfillsDeterministicHistoryEvents() {
        UserAccountDocument u = new UserAccountDocument();
        u.setId(7L);
        u.setLastLoginAt(LocalDateTime.of(2026, 12, 22, 10, 0));
        when(userRepo.findAll()).thenReturn(List.of(u));

        ConversationDocument c1 = new ConversationDocument();
        c1.setId("conv1");
        c1.setUserId(7L);
        c1.setTheme("书友初识");
        c1.setScore(80);
        c1.setCreatedAt(LocalDateTime.of(2026, 12, 10, 10, 0));
        c1.setUpdatedAt(LocalDateTime.of(2026, 12, 10, 10, 8));

        ConversationDocument c2 = new ConversationDocument();
        c2.setId("conv2");
        c2.setUserId(7L);
        c2.setTheme("读书交流");
        c2.setCreatedAt(LocalDateTime.of(2026, 12, 10, 15, 0));

        ConversationDocument c3 = new ConversationDocument();
        c3.setId("conv3");
        c3.setUserId(7L);
        c3.setTheme("读后感分享");
        c3.setScore(70);
        c3.setCreatedAt(LocalDateTime.of(2026, 12, 12, 9, 0));

        ConversationDocument orphan = new ConversationDocument();
        orphan.setId("conv9");
        orphan.setUserId(99L);
        orphan.setTheme("无主会话");
        orphan.setCreatedAt(LocalDateTime.of(2026, 12, 11, 9, 0));

        when(convRepo.findAll()).thenReturn(List.of(c2, c3, c1, orphan));
        when(eventRepo.existsById(anyString())).thenReturn(false);

        int saved = backfill.backfillIfNeeded();

        assertEquals(8, saved);
        ArgumentCaptor<UserEventDocument> cap = ArgumentCaptor.forClass(UserEventDocument.class);
        verify(eventRepo, times(8)).save(cap.capture());
        Map<String, UserEventDocument> byId = cap.getAllValues().stream()
                .collect(Collectors.toMap(UserEventDocument::getId, Function.identity()));

        assertAll(
                () -> assertTrue(byId.containsKey("bf-login-7-20261210")),
                () -> assertTrue(byId.containsKey("bf-start-conv1")),
                () -> assertTrue(byId.containsKey("bf-scored-conv1")),
                () -> assertTrue(byId.containsKey("bf-start-conv2")),
                () -> assertTrue(byId.containsKey("bf-login-7-20261212")),
                () -> assertTrue(byId.containsKey("bf-scored-conv3")),
                () -> assertTrue(byId.containsKey("bf-login-7-20261222")),
                () -> assertFalse(byId.containsKey("bf-start-conv9"), "无账号会话不生成事件"),
                () -> assertEquals(UserEventTypes.SESSION_SCORED, byId.get("bf-scored-conv1").getEvent()),
                () -> assertEquals("书友初识", byId.get("bf-scored-conv1").getTarget()),
                () -> assertEquals(LocalDateTime.of(2026, 12, 12, 9, 8),
                        byId.get("bf-scored-conv3").getCreatedAt(), "updatedAt 缺失时评分为 createdAt+8 分钟"),
                () -> assertEquals("backfill", byId.get("bf-start-conv1").getPlatform()));
        ArgumentCaptor<Document> markerCap = ArgumentCaptor.forClass(Document.class);
        verify(mongoTemplate).save(markerCap.capture(), eq("analytics_meta"));
        assertEquals(UserEventBackfill.MARKER_ID, markerCap.getValue().get("_id"));
    }

    @Test
    void emptyDatabaseDoesNotMarkDone() {
        when(userRepo.findAll()).thenReturn(List.of());
        when(convRepo.findAll()).thenReturn(List.of());

        assertEquals(0, backfill.backfillIfNeeded());

        verify(eventRepo, never()).save(any());
        verify(mongoTemplate, never()).save(any(), eq("analytics_meta"));
    }
}

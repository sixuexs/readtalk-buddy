package com.backend.agent;

import com.backend.document.ConversationDocument;
import com.backend.document.UserProfileDocument;
import com.backend.notification.service.NotificationService;
import com.backend.repository.ConversationRepository;
import com.backend.repository.UserProfileRepository;
import com.backend.user.UserContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 阶段 2 反馈钩子单测：评分后刷新统计时，连续训练里程碑与徽章解锁各发一条站内消息，且当日重复刷新不重复发送。
 */
class NotificationHooksTest {

    @AfterEach
    void clearContext() {
        UserContext.clear();
    }

    private static ConversationDocument scored(String id, int daysAgo, String subSkill, int subScore) {
        ConversationDocument d = new ConversationDocument();
        d.setId(id);
        d.setUserId(1L);
        d.setTheme("茶歇闲聊");
        d.setScore(80);
        d.setCreatedAt(LocalDateTime.now().minusDays(daysAgo));
        ConversationDocument.Evaluation ev = new ConversationDocument.Evaluation();
        ev.setClarity(80);
        ev.setLogicality(80);
        ev.setEmpathyListening(80);
        ev.setInteractivity(80);
        ev.setRelaxation(80);
        Map<String, Integer> subs = new LinkedHashMap<>();
        subs.put(subSkill, subScore);
        ev.setSubScores(subs);
        d.setEvaluation(ev);
        return d;
    }

    @Test
    void streakMilestoneAndBadgeUnlockEmitNotificationsOnce() {
        UserProfileRepository profileRepo = mock(UserProfileRepository.class);
        ConversationRepository convRepo = mock(ConversationRepository.class);
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        when(builder.build()).thenReturn(mock(ChatClient.class));
        NotificationService notifier = mock(NotificationService.class);

        UserProfileDocument profile = new UserProfileDocument();
        profile.setId("default");
        profile.setUserId(1L);
        profile.setStreakDays(2);
        profile.setBestStreak(2);
        profile.setLastActiveDate(LocalDate.now().minusDays(1)); // 昨天练过 → 今天续上第 3 天
        when(profileRepo.findByUserId(1L)).thenReturn(Optional.of(profile));
        when(profileRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(convRepo.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(
                scored("s1", 0, "emotion_naming", 92),
                scored("s2", 1, "emotion_naming", 92),
                scored("s3", 2, "emotion_naming", 92)));

        UserContext.set(1L);
        UserProfileTools tools = new UserProfileTools(profileRepo, convRepo, builder, notifier);
        UserProfileDocument saved = tools.refreshStats(true);

        assertEquals(3, saved.getStreakDays());
        assertNotNull(saved.getBadges());
        assertEquals("emotion_naming", saved.getBadges().get(0).getSubSkill());
        assertEquals(2, saved.getBadges().get(0).getLevel());

        verify(notifier).notifyOnce(eq("streak:1:" + LocalDate.now() + ":3"), eq(1L), eq("streak"),
                eq("连续训练 3 天"), anyString(), eq("/pages/plan/plan?seg=growth"));
        verify(notifier).notifyOnce(eq("badge:1:emotion_naming:2"), eq(1L), eq("badge"),
                contains("情绪命名"), anyString(), eq("/pages/plan/plan?seg=growth"));

        // 同一天再次评分刷新：不重复发送
        tools.refreshStats(true);
        verify(notifier, times(1)).notifyOnce(startsWith("streak:"), anyLong(), anyString(), anyString(), anyString(), anyString());
        verify(notifier, times(1)).notifyOnce(startsWith("badge:"), anyLong(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void nonMilestoneStreakDoesNotNotify() {
        UserProfileRepository profileRepo = mock(UserProfileRepository.class);
        ConversationRepository convRepo = mock(ConversationRepository.class);
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        when(builder.build()).thenReturn(mock(ChatClient.class));
        NotificationService notifier = mock(NotificationService.class);

        UserProfileDocument profile = new UserProfileDocument();
        profile.setId("default");
        profile.setUserId(1L);
        profile.setStreakDays(1);
        profile.setBestStreak(1);
        profile.setLastActiveDate(LocalDate.now().minusDays(1)); // 今天 → 第 2 天，非里程碑
        when(profileRepo.findByUserId(1L)).thenReturn(Optional.of(profile));
        when(profileRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(convRepo.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(
                scored("s1", 0, "paraphrase", 60),
                scored("s2", 1, "paraphrase", 60)));

        UserContext.set(1L);
        UserProfileDocument saved = new UserProfileTools(profileRepo, convRepo, builder, notifier)
                .refreshStats(true);

        assertEquals(2, saved.getStreakDays());
        verify(notifier, never()).notifyOnce(anyString(), anyLong(), anyString(), anyString(), anyString(), anyString());
    }
}

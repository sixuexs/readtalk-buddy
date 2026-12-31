package com.backend.analytics.service;

import com.backend.analytics.UserEventTypes;
import com.backend.analytics.document.UserEventDocument;
import com.backend.analytics.model.AnalyticsContent;
import com.backend.analytics.model.AnalyticsFunnel;
import com.backend.analytics.model.AnalyticsOverview;
import com.backend.analytics.model.AnalyticsRetention;
import com.backend.analytics.repository.UserEventRepository;
import com.backend.document.ConversationDocument;
import com.backend.repository.ConversationRepository;
import com.backend.user.document.UserAccountDocument;
import com.backend.user.repository.UserAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class AnalyticsServiceTest {

    private UserAccountRepository userRepo;
    private ConversationRepository convRepo;
    private UserEventRepository eventRepo;
    private AnalyticsService service;

    @BeforeEach
    void setUp() {
        userRepo = mock(UserAccountRepository.class);
        convRepo = mock(ConversationRepository.class);
        eventRepo = mock(UserEventRepository.class);
        service = new AnalyticsService(userRepo, convRepo, eventRepo);
        when(userRepo.findAll()).thenReturn(List.of());
        when(convRepo.findAll()).thenReturn(List.of());
        when(eventRepo.findByCreatedAtGreaterThanEqualOrderByCreatedAtAsc(any())).thenReturn(List.of());
        when(eventRepo.findByUserIdInOrderByCreatedAtAsc(any())).thenReturn(List.of());
        when(eventRepo.findByEventOrderByCreatedAtAsc(anyString())).thenReturn(List.of());
    }

    private static UserAccountDocument user(long id, boolean enabled, LocalDateTime createdAt) {
        UserAccountDocument u = new UserAccountDocument();
        u.setId(id);
        u.setUsername("u" + id);
        u.setEnabled(enabled);
        u.setCreatedAt(createdAt);
        return u;
    }

    private static ConversationDocument conv(String id, Long userId, String theme, String personality,
                                             Integer score, LocalDateTime createdAt) {
        ConversationDocument c = new ConversationDocument();
        c.setId(id);
        c.setUserId(userId);
        c.setTheme(theme);
        c.setPersonality(personality);
        c.setScore(score);
        c.setCreatedAt(createdAt);
        return c;
    }

    private static UserEventDocument event(Long userId, String event, LocalDateTime at) {
        UserEventDocument e = new UserEventDocument();
        e.setUserId(userId);
        e.setEvent(event);
        e.setCreatedAt(at);
        return e;
    }

    @Test
    void overviewAggregatesActiveTrainingAndSessions() {
        LocalDateTime now = LocalDateTime.now();
        when(userRepo.findAll()).thenReturn(List.of(
                user(1L, true, now.minusDays(2)),
                user(2L, true, now.minusDays(40)),
                user(3L, false, now.minusDays(1))));
        when(convRepo.findAll()).thenReturn(List.of(
                conv("c1", 1L, "书友初识", "慢热", 80, now.minusDays(1)),
                conv("c2", 1L, "读书交流", "社牛", 90, now.minusHours(2)),
                conv("c3", 2L, "书友论道", "慢热", 70, now.minusDays(10)),
                conv("c4", 2L, "书友初识", "慢热", 50, now.minusDays(100)),
                conv("c5", 3L, "茶歇闲聊", "慢热", null, now.minusHours(1))));
        when(eventRepo.findByCreatedAtGreaterThanEqualOrderByCreatedAtAsc(any())).thenReturn(List.of(
                event(1L, UserEventTypes.LOGIN, now),
                event(1L, UserEventTypes.SESSION_SCORED, now),
                event(2L, UserEventTypes.SESSION_SCORED, now.minusDays(2))));

        AnalyticsOverview ov = service.overview(7);

        assertEquals(7, ov.getDays());
        assertEquals(7, ov.getDaily().size());
        AnalyticsOverview.Summary s = ov.getSummary();
        assertAll(
                () -> assertEquals(3, s.getTotalUsers()),
                () -> assertEquals(2, s.getEnabledUsers()),
                () -> assertEquals(2, s.getNewUsers()),
                () -> assertEquals(1, s.getActive().getToday()),
                () -> assertEquals(2, s.getActive().getLast7Days()),
                () -> assertEquals(2, s.getActive().getLast30Days()),
                () -> assertEquals(1, s.getTraining().getToday()),
                () -> assertEquals(2, s.getTraining().getLast7Days()),
                () -> assertEquals(3, s.getSessionsTotal()),
                () -> assertEquals(2, s.getSessionsScored()),
                () -> assertEquals(85.0, s.getOverallAvgScore(), 1e-9));

        String today = LocalDate.now().toString();
        AnalyticsOverview.DailyPoint todayPoint = ov.getDaily().stream()
                .filter(p -> p.getDate().equals(today)).findFirst().orElseThrow();
        assertEquals(1, todayPoint.getActiveUsers());
        assertEquals(1, todayPoint.getTrainingUsers());

        String twoDaysAgo = LocalDate.now().minusDays(2).toString();
        AnalyticsOverview.DailyPoint d2 = ov.getDaily().stream()
                .filter(p -> p.getDate().equals(twoDaysAgo)).findFirst().orElseThrow();
        assertEquals(1, d2.getActiveUsers());
        assertEquals(1, d2.getTrainingUsers());
        assertEquals(1, d2.getNewUsers());
    }

    @Test
    void funnelTracksActivationSteps() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime reg = now.minusDays(10);
        when(userRepo.findAll()).thenReturn(List.of(
                user(1L, true, reg),
                user(2L, true, reg),
                user(3L, true, now.minusDays(29)),
                user(4L, true, now.minusDays(5)),
                user(5L, true, now.minusDays(120))));
        List<UserEventDocument> events = new ArrayList<>();
        // u1：首场 → 评分 → 2 天后第二场并评分 → 注册第 8 天再评分（次周仍训练）
        events.add(event(1L, UserEventTypes.SESSION_START, reg.plusHours(1)));
        events.add(event(1L, UserEventTypes.SESSION_SCORED, reg.plusHours(2)));
        events.add(event(1L, UserEventTypes.SESSION_START, reg.plusDays(2)));
        events.add(event(1L, UserEventTypes.SESSION_SCORED, reg.plusDays(2).plusHours(1)));
        events.add(event(1L, UserEventTypes.SESSION_SCORED, reg.plusDays(8)));
        // u2：只开始首场
        events.add(event(2L, UserEventTypes.SESSION_START, reg.plusHours(1)));
        // u3：首场评分，但第二场在 10 天后
        events.add(event(3L, UserEventTypes.SESSION_START, reg.plusHours(1)));
        events.add(event(3L, UserEventTypes.SESSION_SCORED, reg.plusDays(2)));
        events.add(event(3L, UserEventTypes.SESSION_START, reg.plusDays(10)));
        // u4：仅注册
        when(eventRepo.findByUserIdInOrderByCreatedAtAsc(any())).thenReturn(events);

        AnalyticsFunnel funnel = service.funnel(30);

        assertEquals(30, funnel.getDays());
        assertEquals(4, funnel.getCohortSize());
        List<AnalyticsFunnel.Step> steps = funnel.getSteps();
        assertEquals(5, steps.size());
        assertAll(
                () -> assertEquals("registered", steps.get(0).getKey()),
                () -> assertEquals(4, steps.get(0).getCount()),
                () -> assertEquals(1.0, steps.get(0).getRate(), 1e-9),
                () -> assertNull(steps.get(0).getStepRate()),
                () -> assertEquals(3, steps.get(1).getCount()),
                () -> assertEquals(0.75, steps.get(1).getRate(), 1e-9),
                () -> assertEquals(0.75, steps.get(1).getStepRate(), 1e-9),
                () -> assertEquals(2, steps.get(2).getCount()),
                () -> assertEquals(0.5, steps.get(2).getRate(), 1e-9),
                () -> assertEquals(0.6667, steps.get(2).getStepRate(), 1e-9),
                () -> assertEquals(1, steps.get(3).getCount()),
                () -> assertEquals(0.25, steps.get(3).getRate(), 1e-9),
                () -> assertEquals(0.5, steps.get(3).getStepRate(), 1e-9),
                () -> assertEquals(1, steps.get(4).getCount()),
                () -> assertEquals(0.25, steps.get(4).getRate(), 1e-9),
                () -> assertEquals(1.0, steps.get(4).getStepRate(), 1e-9));
    }

    @Test
    void funnelHandlesEmptyCohort() {
        when(userRepo.findAll()).thenReturn(List.of(user(9L, true, LocalDateTime.now().minusDays(400))));

        AnalyticsFunnel funnel = service.funnel(30);

        assertEquals(0, funnel.getCohortSize());
        funnel.getSteps().forEach(step -> assertNull(step.getRate()));
    }

    @Test
    void retentionBuildsCohortMatrixByRegistrationWeek() {
        LocalDate currentWeekStart = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate twoWeeksAgo = currentWeekStart.minusWeeks(2);
        LocalDateTime reg1 = twoWeeksAgo.atTime(9, 0);
        LocalDateTime reg2 = twoWeeksAgo.plusDays(1).atTime(10, 0);
        LocalDateTime reg3 = LocalDate.now().atTime(8, 0);
        when(userRepo.findAll()).thenReturn(List.of(
                user(1L, true, reg1),
                user(2L, true, reg2),
                user(3L, true, reg3),
                user(4L, true, currentWeekStart.minusWeeks(5).atTime(8, 0))));
        when(eventRepo.findByEventOrderByCreatedAtAsc(UserEventTypes.SESSION_SCORED)).thenReturn(List.of(
                event(1L, UserEventTypes.SESSION_SCORED, twoWeeksAgo.plusDays(1).atTime(12, 0)),
                event(1L, UserEventTypes.SESSION_SCORED, twoWeeksAgo.plusWeeks(1).plusDays(1).atTime(12, 0)),
                event(3L, UserEventTypes.SESSION_SCORED, reg3.plusHours(1))));

        AnalyticsRetention retention = service.retention(4);

        assertEquals(4, retention.getWeeks());
        assertEquals(4, retention.getCohorts().size());

        AnalyticsRetention.Cohort cohort2 = cohortOf(retention, twoWeeksAgo);
        assertEquals(2, cohort2.getRegistered());
        assertEquals(3, cohort2.getCells().size());
        assertAll(
                () -> assertEquals(0, cohort2.getCells().get(0).getOffset()),
                () -> assertEquals(1, cohort2.getCells().get(0).getActive()),
                () -> assertEquals(0.5, cohort2.getCells().get(0).getRate(), 1e-9),
                () -> assertEquals(1, cohort2.getCells().get(1).getActive()),
                () -> assertEquals(0.5, cohort2.getCells().get(1).getRate(), 1e-9),
                () -> assertEquals(0, cohort2.getCells().get(2).getActive()),
                () -> assertEquals(0.0, cohort2.getCells().get(2).getRate(), 1e-9));

        AnalyticsRetention.Cohort cohortCurrent = cohortOf(retention, currentWeekStart);
        assertEquals(1, cohortCurrent.getRegistered());
        assertEquals(1, cohortCurrent.getCells().size());
        assertEquals(1.0, cohortCurrent.getCells().get(0).getRate(), 1e-9);

        AnalyticsRetention.Cohort empty = cohortOf(retention, currentWeekStart.minusWeeks(1));
        assertEquals(0, empty.getRegistered());
        assertNull(empty.getCells().get(0).getRate());
    }

    private static AnalyticsRetention.Cohort cohortOf(AnalyticsRetention r, LocalDate weekStart) {
        return r.getCohorts().stream()
                .filter(c -> c.getWeek().equals(weekStart.toString())).findFirst().orElseThrow();
    }

    @Test
    void contentAggregatesThemePersonalityAndFollowup() {
        LocalDateTime now = LocalDateTime.now();
        when(convRepo.findAll()).thenReturn(List.of(
                conv("c1", 1L, "主题A", "P1", 80, now.minusDays(10)),
                conv("c2", 1L, "主题A", "P2", 60, now.minusDays(8)),
                conv("c3", 2L, "主题A", "P1", null, now.minusDays(9)),
                conv("c4", 3L, "主题B", "P2", 70, now.minusDays(2)),
                conv("c5", 4L, "主题B", "P1", 90, now.minusDays(12)),
                conv("c6", 4L, "主题B", "P2", 80, now.minusDays(6)),
                conv("c7", 5L, "主题A", "P1", 50, now.minusDays(100))));

        AnalyticsContent content = service.content(30);

        assertEquals(2, content.getThemes().size());
        AnalyticsContent.Item themeA = itemOf(content.getThemes(), "主题A");
        assertAll(
                () -> assertEquals(3, themeA.getSessions()),
                () -> assertEquals(2, themeA.getScored()),
                () -> assertEquals(70.0, themeA.getAvgScore(), 1e-9),
                () -> assertEquals(3, themeA.getEligibleSessions()),
                () -> assertEquals(1, themeA.getFollowedSessions()),
                () -> assertEquals(0.3333, themeA.getFollowup7dRate(), 1e-9));
        AnalyticsContent.Item themeB = itemOf(content.getThemes(), "主题B");
        assertAll(
                () -> assertEquals(3, themeB.getSessions()),
                () -> assertEquals(3, themeB.getScored()),
                () -> assertEquals(80.0, themeB.getAvgScore(), 1e-9),
                () -> assertEquals(1, themeB.getEligibleSessions()),
                () -> assertEquals(1, themeB.getFollowedSessions()),
                () -> assertEquals(1.0, themeB.getFollowup7dRate(), 1e-9));

        assertEquals(2, content.getPersonalities().size());
        AnalyticsContent.Item p1 = itemOf(content.getPersonalities(), "P1");
        assertAll(
                () -> assertEquals(3, p1.getSessions()),
                () -> assertEquals(2, p1.getScored()),
                () -> assertEquals(85.0, p1.getAvgScore(), 1e-9),
                () -> assertEquals(3, p1.getEligibleSessions()),
                () -> assertEquals(2, p1.getFollowedSessions()),
                () -> assertEquals(0.6667, p1.getFollowup7dRate(), 1e-9));
        AnalyticsContent.Item p2 = itemOf(content.getPersonalities(), "P2");
        assertAll(
                () -> assertEquals(3, p2.getSessions()),
                () -> assertEquals(3, p2.getScored()),
                () -> assertEquals(70.0, p2.getAvgScore(), 1e-9),
                () -> assertEquals(1, p2.getEligibleSessions()),
                () -> assertEquals(0, p2.getFollowedSessions()),
                () -> assertEquals(0.0, p2.getFollowup7dRate(), 1e-9));
    }

    private static AnalyticsContent.Item itemOf(List<AnalyticsContent.Item> items, String name) {
        return items.stream().filter(i -> name.equals(i.getName())).findFirst().orElseThrow();
    }
}

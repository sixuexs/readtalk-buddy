package com.backend.admin.service;

import com.backend.admin.model.DashboardOverview;
import com.backend.document.ConversationDocument;
import com.backend.document.UserProfileDocument;
import com.backend.repository.ConversationRepository;
import com.backend.repository.UserProfileRepository;
import com.backend.repository.VirtualCharacterRepository;
import com.backend.user.document.UserAccountDocument;
import com.backend.user.repository.UserAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 仪表盘聚合服务纯单元测试（Mockito mock 仓库与预警服务，不启动 Spring）。
 */
class AdminDashboardServiceTest {

    private ConversationRepository conversationRepo;
    private UserProfileRepository userProfileRepo;
    private VirtualCharacterRepository virtualCharacterRepo;
    private UserAccountRepository userAccountRepo;
    private AdminDashboardService service;

    @BeforeEach
    void setUp() {
        conversationRepo = mock(ConversationRepository.class);
        userProfileRepo = mock(UserProfileRepository.class);
        virtualCharacterRepo = mock(VirtualCharacterRepository.class);
        userAccountRepo = mock(UserAccountRepository.class);
        service = new AdminDashboardService(conversationRepo, userProfileRepo,
                virtualCharacterRepo, userAccountRepo);

        when(conversationRepo.findAll()).thenReturn(List.of());
        when(userProfileRepo.findAll()).thenReturn(List.of());
        when(userAccountRepo.findAll()).thenReturn(List.of());
        when(virtualCharacterRepo.count()).thenReturn(0L);
    }

    // ──── 测试 1：空库全零值 ────

    @Test
    void emptyDatabaseReturnsAllZeros() {
        DashboardOverview overview = service.overview();

        assertAll(
                () -> assertEquals(0L, overview.getCounts().getConversationsTotal()),
                () -> assertEquals(0L, overview.getCounts().getConversationsScored()),
                () -> assertEquals(0L, overview.getCounts().getConversationsUnscored()),
                () -> assertEquals(0L, overview.getCounts().getOriginSimulation()),
                () -> assertEquals(0L, overview.getCounts().getOriginOffline()),
                () -> assertEquals(0L, overview.getCounts().getVirtualCharactersTotal()),
                () -> assertEquals(0.0, overview.getScore().getOverallAvg(), 1e-9),
                () -> assertEquals(0.0, overview.getScore().getDimensionAvgs().getClarity(), 1e-9),
                () -> assertEquals(0.0, overview.getScore().getDimensionAvgs().getLogicality(), 1e-9),
                () -> assertEquals(0.0, overview.getScore().getDimensionAvgs().getEmpathyListening(), 1e-9),
                () -> assertEquals(0.0, overview.getScore().getDimensionAvgs().getInteractivity(), 1e-9),
                () -> assertEquals(0.0, overview.getScore().getDimensionAvgs().getRelaxation(), 1e-9),
                () -> assertTrue(overview.getScore().getTrend().isEmpty()),
                () -> assertEquals(List.of("<60", "60-69", "70-79", "80-89", "90+"),
                        labels(overview.getScore().getDistribution())),
                () -> assertEquals(16, overview.getSubSkills().size()),
                () -> assertTrue(overview.getSubSkills().stream()
                        .allMatch(s -> s.getAvg() == null && s.getSampleCount() == 0)),
                () -> assertEquals(0, overview.getGrowth().getStreakDays()),
                () -> assertEquals(0, overview.getGrowth().getBestStreak()),
                () -> assertEquals(0, overview.getGrowth().getBadgesCount()));
        // 分布桶 count 全为 0
        overview.getScore().getDistribution()
                .forEach(bucket -> assertEquals(0L, bucket.getCount()));
    }

    // ──── 测试 2：汇总统计 / 均值 / 分数段 / 趋势 / origin null 归类 ────

    @Test
    void aggregatesCountsScoresDistributionAndTrend() {
        LocalDateTime t1 = LocalDateTime.of(2026, 11, 1, 10, 0);
        LocalDateTime t2 = LocalDateTime.of(2026, 11, 2, 10, 0);
        LocalDateTime t3 = LocalDateTime.of(2026, 11, 3, 10, 0);
        LocalDateTime t4 = LocalDateTime.of(2026, 11, 4, 10, 0);
        List<ConversationDocument> documents = List.of(
                scored("s1", 55, null, t1, 60, 50, 40, 70, 90),          // origin null → simulation
                scored("s2", 72, "simulation", t2, 70, 60, 50, 80, 80),
                scored("s3", 88, "offline", t3, 80, 70, 60, 90, 70),
                unscored("s4", "offline", t4));
        when(conversationRepo.findAll()).thenReturn(documents);

        DashboardOverview overview = service.overview();

        assertAll(
                () -> assertEquals(4L, overview.getCounts().getConversationsTotal()),
                () -> assertEquals(3L, overview.getCounts().getConversationsScored()),
                () -> assertEquals(1L, overview.getCounts().getConversationsUnscored()),
                // origin null（s1）归入 simulation：s1 + s2
                () -> assertEquals(2L, overview.getCounts().getOriginSimulation()),
                () -> assertEquals(2L, overview.getCounts().getOriginOffline()),
                () -> assertEquals(71.67, overview.getScore().getOverallAvg(), 1e-9),
                () -> assertEquals(70.0, overview.getScore().getDimensionAvgs().getClarity(), 1e-9),
                () -> assertEquals(60.0, overview.getScore().getDimensionAvgs().getLogicality(), 1e-9),
                () -> assertEquals(50.0, overview.getScore().getDimensionAvgs().getEmpathyListening(), 1e-9),
                () -> assertEquals(80.0, overview.getScore().getDimensionAvgs().getInteractivity(), 1e-9),
                () -> assertEquals(80.0, overview.getScore().getDimensionAvgs().getRelaxation(), 1e-9));

        // 分数段：55→<60，72→70-79，88→80-89
        assertAll(
                () -> assertEquals(1L, overview.getScore().getDistribution().get(0).getCount()),
                () -> assertEquals(0L, overview.getScore().getDistribution().get(1).getCount()),
                () -> assertEquals(1L, overview.getScore().getDistribution().get(2).getCount()),
                () -> assertEquals(1L, overview.getScore().getDistribution().get(3).getCount()),
                () -> assertEquals(0L, overview.getScore().getDistribution().get(4).getCount()));

        // 趋势：按 createdAt 正序，且只含已评分会话
        List<DashboardOverview.TrendPoint> trend = overview.getScore().getTrend();
        assertEquals(List.of("s1", "s2", "s3"),
                trend.stream().map(DashboardOverview.TrendPoint::getSessionId).toList());
        assertEquals(55, trend.get(0).getScore().intValue());
        assertEquals("主题-s2", trend.get(1).getTheme());
        assertEquals(t3, trend.get(2).getCreatedAt());
    }

    // ──── 测试 3：趋势只取最近 20 场且正序 ────

    @Test
    void trendLimitedToRecent20InAscendingOrder() {
        LocalDateTime base = LocalDateTime.of(2026, 1, 1, 0, 0);
        List<ConversationDocument> documents = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            documents.add(scored("s" + i, 60 + i, null, base.plusMinutes(i),
                    70, 70, 70, 70, 70));
        }
        Collections.reverse(documents); // 输入乱序，验证按 createdAt 重排
        when(conversationRepo.findAll()).thenReturn(documents);

        List<DashboardOverview.TrendPoint> trend = service.overview().getScore().getTrend();

        assertEquals(20, trend.size());
        assertEquals("s5", trend.get(0).getSessionId());
        assertEquals("s24", trend.get(19).getSessionId());
        for (int i = 1; i < trend.size(); i++) {
            assertTrue(trend.get(i).getCreatedAt().isAfter(trend.get(i - 1).getCreatedAt()),
                    "趋势应按 createdAt 正序");
        }
    }

    // ──── 测试 4：画像缺失时 subSkills 仍 16 项且 avg=null ────

    @Test
    void missingProfileKeeps16SubSkillsWithNullAverage() {
        List<DashboardOverview.SubSkillStat> subSkills = service.overview().getSubSkills();

        assertEquals(16, subSkills.size());
        assertTrue(subSkills.stream().allMatch(s -> s.getAvg() == null && s.getSampleCount() == 0));
        DashboardOverview.SubSkillStat first = subSkills.get(0);
        assertEquals("filler_control", first.getKey());
        assertEquals("填充词控制", first.getCnName());
        assertEquals("clarity", first.getDimension());
    }

    // ──── 测试 5：子技能均值/样本数按 key 映射 ────

    @Test
    void subSkillAveragesAndSampleCountsMapped() {
        UserProfileDocument profile = new UserProfileDocument();
        profile.setSubSkillAverages(Map.of("filler_control", 82, "active_questioning", 65));
        profile.setSubSkillSampleCount(Map.of("filler_control", 3));
        when(userProfileRepo.findAll()).thenReturn(List.of(profile));

        List<DashboardOverview.SubSkillStat> subSkills = service.overview().getSubSkills();

        assertEquals(16, subSkills.size());
        DashboardOverview.SubSkillStat filler = findSubSkill(subSkills, "filler_control");
        assertEquals(82, filler.getAvg().intValue());
        assertEquals(3, filler.getSampleCount());
        assertEquals("填充词控制", filler.getCnName());
        assertEquals("clarity", filler.getDimension());

        DashboardOverview.SubSkillStat active = findSubSkill(subSkills, "active_questioning");
        assertEquals(65, active.getAvg().intValue());
        assertEquals(0, active.getSampleCount());

        // 其余 14 项无样本
        assertEquals(14, subSkills.stream().filter(s -> s.getAvg() == null).count());
    }

    // ──── 测试 6：虚拟角色数 / 成长区 ────

    @Test
    void virtualCharactersAndGrowth() {
        when(virtualCharacterRepo.count()).thenReturn(4L);

        UserProfileDocument profile = new UserProfileDocument();
        profile.setStreakDays(5);
        profile.setBestStreak(9);
        profile.setBadges(List.of(
                new UserProfileDocument.BadgeRecord("filler_control", 1, null, null),
                new UserProfileDocument.BadgeRecord("paraphrase", 2, null, null)));
        when(userProfileRepo.findAll()).thenReturn(List.of(profile));

        DashboardOverview overview = service.overview();

        assertAll(
                () -> assertEquals(4L, overview.getCounts().getVirtualCharactersTotal()),
                () -> assertEquals(5, overview.getGrowth().getStreakDays()),
                () -> assertEquals(9, overview.getGrowth().getBestStreak()),
                () -> assertEquals(2, overview.getGrowth().getBadgesCount()));
    }

    // ──── 测试 8：evaluation 为 null 的已评分会话计入总分但不计入维度均值 ────

    @Test
    void scoredWithoutEvaluationCountsInOverallButNotDimensionAverages() {
        LocalDateTime t1 = LocalDateTime.of(2026, 11, 1, 10, 0);
        when(conversationRepo.findAll())
                .thenReturn(List.of(scoredWithoutEvaluation("s1", 80, null, t1)));

        DashboardOverview overview = service.overview();

        assertAll(
                () -> assertEquals(80.0, overview.getScore().getOverallAvg(), 1e-9),
                () -> assertEquals(0.0, overview.getScore().getDimensionAvgs().getClarity(), 1e-9),
                () -> assertEquals(0L, overview.getScore().getDistribution().get(0).getCount()),
                () -> assertEquals(1L, overview.getScore().getDistribution().get(3).getCount()),
                () -> assertEquals(1, overview.getScore().getTrend().size()));
    }

    // ──── 测试 9：多用户聚合（用户计数 / 子技能跨用户均值 / 成长区求和取最大） ────

    @Test
    void aggregatesUsersAndMultiUserProfiles() {
        UserAccountDocument enabled = new UserAccountDocument();
        enabled.setId(1L);
        enabled.setEnabled(true);
        UserAccountDocument disabled = new UserAccountDocument();
        disabled.setId(2L);
        disabled.setEnabled(false);
        when(userAccountRepo.findAll()).thenReturn(List.of(enabled, disabled));

        UserProfileDocument p1 = new UserProfileDocument();
        p1.setUserId(1L);
        p1.setSubSkillAverages(Map.of("filler_control", 80));
        p1.setSubSkillSampleCount(Map.of("filler_control", 3));
        p1.setStreakDays(2);
        p1.setBestStreak(5);
        p1.setBadges(List.of(new UserProfileDocument.BadgeRecord("filler_control", 1, null, null)));
        UserProfileDocument p2 = new UserProfileDocument();
        p2.setUserId(2L);
        p2.setSubSkillAverages(Map.of("filler_control", 90, "paraphrase", 70));
        p2.setSubSkillSampleCount(Map.of("filler_control", 4, "paraphrase", 2));
        p2.setStreakDays(3);
        p2.setBestStreak(7);
        p2.setBadges(List.of(
                new UserProfileDocument.BadgeRecord("filler_control", 2, null, null),
                new UserProfileDocument.BadgeRecord("paraphrase", 1, null, null)));
        when(userProfileRepo.findAll()).thenReturn(List.of(p1, p2));

        DashboardOverview overview = service.overview();

        assertAll(
                () -> assertEquals(2L, overview.getCounts().getUsersTotal()),
                () -> assertEquals(1L, overview.getCounts().getUsersEnabled()),
                () -> assertEquals(85, findSubSkill(overview.getSubSkills(), "filler_control").getAvg().intValue()),
                () -> assertEquals(7, findSubSkill(overview.getSubSkills(), "filler_control").getSampleCount()),
                () -> assertEquals(70, findSubSkill(overview.getSubSkills(), "paraphrase").getAvg().intValue()),
                () -> assertEquals(2, findSubSkill(overview.getSubSkills(), "paraphrase").getSampleCount()),
                () -> assertEquals(5, overview.getGrowth().getStreakDays()),
                () -> assertEquals(7, overview.getGrowth().getBestStreak()),
                () -> assertEquals(3, overview.getGrowth().getBadgesCount()));
    }

    // ──── 夹具 ────

    private static ConversationDocument scored(String id, int score, String origin, LocalDateTime createdAt,
                                               int clarity, int logicality, int empathyListening,
                                               int interactivity, int relaxation) {
        ConversationDocument doc = baseConversation(id, score, origin, createdAt);
        ConversationDocument.Evaluation evaluation = new ConversationDocument.Evaluation();
        evaluation.setClarity(clarity);
        evaluation.setLogicality(logicality);
        evaluation.setEmpathyListening(empathyListening);
        evaluation.setInteractivity(interactivity);
        evaluation.setRelaxation(relaxation);
        doc.setEvaluation(evaluation);
        return doc;
    }

    private static ConversationDocument scoredWithoutEvaluation(String id, int score, String origin,
                                                                LocalDateTime createdAt) {
        return baseConversation(id, score, origin, createdAt);
    }

    private static ConversationDocument unscored(String id, String origin, LocalDateTime createdAt) {
        return baseConversation(id, null, origin, createdAt);
    }

    private static ConversationDocument baseConversation(String id, Integer score, String origin,
                                                          LocalDateTime createdAt) {
        ConversationDocument doc = new ConversationDocument();
        doc.setId(id);
        doc.setTheme("主题-" + id);
        doc.setPersonality("性格-" + id);
        doc.setScore(score);
        doc.setOrigin(origin);
        doc.setCreatedAt(createdAt);
        return doc;
    }


    private static List<String> labels(List<DashboardOverview.Bucket> buckets) {
        return buckets.stream().map(DashboardOverview.Bucket::getLabel).toList();
    }

    private static DashboardOverview.SubSkillStat findSubSkill(List<DashboardOverview.SubSkillStat> stats,
                                                               String key) {
        return stats.stream()
                .filter(s -> key.equals(s.getKey()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("缺少子技能: " + key));
    }
}

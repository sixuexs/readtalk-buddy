package com.backend.admin.service;

import com.backend.admin.model.DashboardOverview;
import com.backend.document.ContactDocument;
import com.backend.document.ConversationDocument;
import com.backend.document.UserProfileDocument;
import com.backend.repository.ContactRepository;
import com.backend.repository.ConversationRepository;
import com.backend.repository.UserProfileRepository;
import com.backend.repository.VirtualCharacterRepository;
import com.backend.service.WarningService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 仪表盘聚合服务纯单元测试（Mockito mock 仓库与预警服务，不启动 Spring）。
 */
class AdminDashboardServiceTest {

    private ConversationRepository conversationRepo;
    private ContactRepository contactRepo;
    private UserProfileRepository userProfileRepo;
    private VirtualCharacterRepository virtualCharacterRepo;
    private WarningService warningService;
    private AdminDashboardService service;

    @BeforeEach
    void setUp() {
        conversationRepo = mock(ConversationRepository.class);
        contactRepo = mock(ContactRepository.class);
        userProfileRepo = mock(UserProfileRepository.class);
        virtualCharacterRepo = mock(VirtualCharacterRepository.class);
        warningService = mock(WarningService.class);
        service = new AdminDashboardService(conversationRepo, contactRepo, userProfileRepo,
                virtualCharacterRepo, warningService);

        when(conversationRepo.findAll()).thenReturn(List.of());
        when(contactRepo.findAll()).thenReturn(List.of());
        when(userProfileRepo.findDefault()).thenReturn(Optional.empty());
        when(virtualCharacterRepo.count()).thenReturn(0L);
        when(warningService.checkAllContacts())
                .thenReturn(Map.<String, Object>of("warnings", List.of(), "reminders", List.of()));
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
                () -> assertEquals(0L, overview.getCounts().getContactsTotal()),
                () -> assertEquals(0L, overview.getCounts().getVirtualCharactersTotal()),
                () -> assertEquals(0L, overview.getCounts().getWarningsTotal()),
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
                () -> assertEquals(List.of("0-39", "40-69", "70-100"),
                        labels(overview.getIntimacyDistribution())),
                () -> assertEquals(0, overview.getGrowth().getStreakDays()),
                () -> assertEquals(0, overview.getGrowth().getBestStreak()),
                () -> assertEquals(0, overview.getGrowth().getBadgesCount()));
        // 分布桶 count 全为 0
        overview.getScore().getDistribution()
                .forEach(bucket -> assertEquals(0L, bucket.getCount()));
        overview.getIntimacyDistribution()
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
        when(userProfileRepo.findDefault()).thenReturn(Optional.of(profile));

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

    // ──── 测试 6：联系人亲密度分布 / 预警数 / 虚拟角色数 / 成长区 ────

    @Test
    void contactsIntimacyDistributionWarningsAndGrowth() {
        when(contactRepo.findAll()).thenReturn(List.of(
                contact("c1", 10), contact("c2", 45), contact("c3", 88)));
        when(virtualCharacterRepo.count()).thenReturn(4L);
        when(warningService.checkAllContacts()).thenReturn(Map.<String, Object>of(
                "warnings", List.of(Map.of("contactId", "c1"), Map.of("contactId", "c2")),
                "reminders", List.of()));

        UserProfileDocument profile = new UserProfileDocument();
        profile.setStreakDays(5);
        profile.setBestStreak(9);
        profile.setBadges(List.of(
                new UserProfileDocument.BadgeRecord("filler_control", 1, null, null),
                new UserProfileDocument.BadgeRecord("paraphrase", 2, null, null)));
        when(userProfileRepo.findDefault()).thenReturn(Optional.of(profile));

        DashboardOverview overview = service.overview();

        assertAll(
                () -> assertEquals(3L, overview.getCounts().getContactsTotal()),
                () -> assertEquals(4L, overview.getCounts().getVirtualCharactersTotal()),
                () -> assertEquals(2L, overview.getCounts().getWarningsTotal()),
                () -> assertEquals(5, overview.getGrowth().getStreakDays()),
                () -> assertEquals(9, overview.getGrowth().getBestStreak()),
                () -> assertEquals(2, overview.getGrowth().getBadgesCount()));

        assertAll(
                () -> assertEquals(1L, overview.getIntimacyDistribution().get(0).getCount()),
                () -> assertEquals(1L, overview.getIntimacyDistribution().get(1).getCount()),
                () -> assertEquals(1L, overview.getIntimacyDistribution().get(2).getCount()));
    }

    // ──── 测试 7：预警服务异常降级为 0 ────

    @Test
    void warningServiceFailureFallsBackToZeroWarnings() {
        when(warningService.checkAllContacts()).thenThrow(new RuntimeException("mongo down"));

        DashboardOverview overview = service.overview();

        assertEquals(0L, overview.getCounts().getWarningsTotal());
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

    private static ContactDocument contact(String id, int intimacy) {
        ContactDocument contact = new ContactDocument();
        contact.setId(id);
        contact.setName("联系人-" + id);
        contact.setIntimacy(intimacy);
        return contact;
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

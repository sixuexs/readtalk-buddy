package com.backend.admin.service;

import com.backend.admin.model.DashboardOverview;
import com.backend.constant.SubSkillConstants;
import com.backend.document.ContactDocument;
import com.backend.document.ConversationDocument;
import com.backend.document.UserProfileDocument;
import com.backend.repository.ContactRepository;
import com.backend.repository.ConversationRepository;
import com.backend.repository.UserProfileRepository;
import com.backend.repository.VirtualCharacterRepository;
import com.backend.service.WarningService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * 后台仪表盘聚合服务（单用户演示版，演示级数据量）。
 *
 * <p>数据获取策略：conversation / contacts 全量 {@code findAll()} 后内存聚合，避免为
 * 演示规模引入复杂聚合管道；画像取 {@code findDefault()}（可能为空，全部字段容错）；
 * 预警数复用 {@link WarningService#checkAllContacts()}（失败降级 0）。
 *
 * <p>容错约定：evaluation/messages/origin 等字段可为 null；origin 为 null/空白按
 * simulation 统计；画像缺失时 subSkills 仍返回 16 项（avg=null、sampleCount=0）。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AdminDashboardService {

    private static final String ORIGIN_SIMULATION = "simulation";
    private static final String ORIGIN_OFFLINE = "offline";
    /** 趋势图最多展示的已评分会话数（取最近 N 场，按 createdAt 正序输出）。 */
    private static final int TREND_LIMIT = 20;

    private final ConversationRepository conversationRepo;
    private final ContactRepository contactRepo;
    private final UserProfileRepository userProfileRepo;
    private final VirtualCharacterRepository virtualCharacterRepo;
    private final WarningService warningService;

    /** 仪表盘总览。 */
    public DashboardOverview overview() {
        List<ConversationDocument> conversations = nullSafe(conversationRepo.findAll());
        List<ContactDocument> contacts = nullSafe(contactRepo.findAll());
        UserProfileDocument profile = loadProfile();

        DashboardOverview overview = new DashboardOverview();
        overview.setCounts(buildCounts(conversations, contacts));
        overview.setScore(buildScore(conversations));
        overview.setSubSkills(buildSubSkills(profile));
        overview.setIntimacyDistribution(buildIntimacyDistribution(contacts));
        overview.setGrowth(buildGrowth(profile));
        return overview;
    }

    private UserProfileDocument loadProfile() {
        Optional<UserProfileDocument> profile = userProfileRepo.findDefault();
        return profile == null ? null : profile.orElse(null);
    }

    // ──── 统计卡 ────

    private DashboardOverview.Counts buildCounts(List<ConversationDocument> conversations,
                                                 List<ContactDocument> contacts) {
        long total = 0;
        long scored = 0;
        long originSimulation = 0;
        long originOffline = 0;
        for (ConversationDocument c : conversations) {
            if (c == null) {
                continue;
            }
            total++;
            if (c.getScore() != null) {
                scored++;
            }
            String origin = normalizedOrigin(c.getOrigin());
            if (ORIGIN_SIMULATION.equals(origin)) {
                originSimulation++;
            } else if (ORIGIN_OFFLINE.equals(origin)) {
                originOffline++;
            }
        }
        long contactsTotal = contacts.stream().filter(Objects::nonNull).count();
        return new DashboardOverview.Counts(total, scored, total - scored,
                originSimulation, originOffline, contactsTotal,
                virtualCharacterRepo.count(), countWarnings());
    }

    /** 预警总数：复用规则引擎，异常降级 0（仪表盘不应因预警失败整体报错）。 */
    private long countWarnings() {
        try {
            Map<String, Object> result = warningService.checkAllContacts();
            Object warnings = result == null ? null : result.get("warnings");
            if (warnings instanceof Collection<?> collection) {
                return collection.size();
            }
        } catch (Exception e) {
            log.warn("仪表盘统计预警数失败，按 0 处理: {}", e.getMessage());
        }
        return 0L;
    }

    // ──── 评分区 ────

    private DashboardOverview.Score buildScore(List<ConversationDocument> conversations) {
        List<Integer> scores = new ArrayList<>();
        List<Integer> clarity = new ArrayList<>();
        List<Integer> logicality = new ArrayList<>();
        List<Integer> empathyListening = new ArrayList<>();
        List<Integer> interactivity = new ArrayList<>();
        List<Integer> relaxation = new ArrayList<>();

        for (ConversationDocument c : conversations) {
            if (c == null || c.getScore() == null) {
                continue;
            }
            scores.add(c.getScore());
            ConversationDocument.Evaluation evaluation = c.getEvaluation();
            if (evaluation == null) {
                continue;
            }
            clarity.add(evaluation.getClarity());
            logicality.add(evaluation.getLogicality());
            empathyListening.add(evaluation.getEmpathyListening());
            interactivity.add(evaluation.getInteractivity());
            relaxation.add(evaluation.getRelaxation());
        }

        DashboardOverview.DimensionAvgs dimensionAvgs = new DashboardOverview.DimensionAvgs(
                average(clarity), average(logicality), average(empathyListening),
                average(interactivity), average(relaxation));

        return new DashboardOverview.Score(average(scores), dimensionAvgs,
                buildDistribution(scores), buildTrend(conversations));
    }

    /** 分数段：&lt;60 / 60-69 / 70-79 / 80-89 / 90+。 */
    private List<DashboardOverview.Bucket> buildDistribution(List<Integer> scores) {
        long[] buckets = new long[5];
        for (Integer score : scores) {
            int value = score;
            if (value < 60) {
                buckets[0]++;
            } else if (value < 70) {
                buckets[1]++;
            } else if (value < 80) {
                buckets[2]++;
            } else if (value < 90) {
                buckets[3]++;
            } else {
                buckets[4]++;
            }
        }
        return List.of(
                new DashboardOverview.Bucket("<60", buckets[0]),
                new DashboardOverview.Bucket("60-69", buckets[1]),
                new DashboardOverview.Bucket("70-79", buckets[2]),
                new DashboardOverview.Bucket("80-89", buckets[3]),
                new DashboardOverview.Bucket("90+", buckets[4]));
    }

    /** 最近 20 场已评分会话，按 createdAt 正序（createdAt 为 null 的排最后）。 */
    private List<DashboardOverview.TrendPoint> buildTrend(List<ConversationDocument> conversations) {
        List<ConversationDocument> scoredDocs = conversations.stream()
                .filter(c -> c != null && c.getScore() != null)
                .sorted(Comparator.comparing(ConversationDocument::getCreatedAt,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        int from = Math.max(0, scoredDocs.size() - TREND_LIMIT);
        List<DashboardOverview.TrendPoint> trend = new ArrayList<>(scoredDocs.size() - from);
        for (int i = from; i < scoredDocs.size(); i++) {
            ConversationDocument c = scoredDocs.get(i);
            trend.add(new DashboardOverview.TrendPoint(
                    c.getId(), c.getTheme(), c.getScore(), c.getCreatedAt()));
        }
        return trend;
    }

    // ──── 子技能 ────

    /** 16 项子技能全列出；画像缺失时 avg=null、sampleCount=0。 */
    private List<DashboardOverview.SubSkillStat> buildSubSkills(UserProfileDocument profile) {
        Map<String, Integer> averages = profile == null || profile.getSubSkillAverages() == null
                ? Map.of() : profile.getSubSkillAverages();
        Map<String, Integer> sampleCounts = profile == null || profile.getSubSkillSampleCount() == null
                ? Map.of() : profile.getSubSkillSampleCount();

        List<DashboardOverview.SubSkillStat> stats = new ArrayList<>(SubSkillConstants.ALL.size());
        for (SubSkillConstants.SubSkill subSkill : SubSkillConstants.ALL) {
            stats.add(new DashboardOverview.SubSkillStat(
                    subSkill.key(), subSkill.cnName(), subSkill.dimension(),
                    averages.get(subSkill.key()),
                    sampleCounts.getOrDefault(subSkill.key(), 0)));
        }
        return stats;
    }

    // ──── 亲密度分布 ────

    /** 亲密度分箱：0-39 / 40-69 / 70-100（&lt;0 容错并入首段）。 */
    private List<DashboardOverview.Bucket> buildIntimacyDistribution(List<ContactDocument> contacts) {
        long[] buckets = new long[3];
        for (ContactDocument contact : contacts) {
            if (contact == null) {
                continue;
            }
            int intimacy = contact.getIntimacy();
            if (intimacy <= 39) {
                buckets[0]++;
            } else if (intimacy <= 69) {
                buckets[1]++;
            } else {
                buckets[2]++;
            }
        }
        return List.of(
                new DashboardOverview.Bucket("0-39", buckets[0]),
                new DashboardOverview.Bucket("40-69", buckets[1]),
                new DashboardOverview.Bucket("70-100", buckets[2]));
    }

    // ──── 成长区 ────

    private DashboardOverview.Growth buildGrowth(UserProfileDocument profile) {
        if (profile == null) {
            return new DashboardOverview.Growth(0, 0, 0);
        }
        int badgesCount = profile.getBadges() == null ? 0 : profile.getBadges().size();
        return new DashboardOverview.Growth(profile.getStreakDays(), profile.getBestStreak(), badgesCount);
    }

    // ──── 工具方法 ────

    /** 规范化来源：null/空白按 simulation；其余 trim + 小写。 */
    private static String normalizedOrigin(String origin) {
        if (origin == null || origin.isBlank()) {
            return ORIGIN_SIMULATION;
        }
        return origin.trim().toLowerCase(Locale.ROOT);
    }

    /** 均值：空列表返回 0，否则四舍五入到两位小数。 */
    private static double average(List<Integer> values) {
        if (values.isEmpty()) {
            return 0.0;
        }
        double sum = values.stream().mapToInt(Integer::intValue).sum();
        return Math.round(sum / values.size() * 100.0) / 100.0;
    }

    private static <T> List<T> nullSafe(List<T> list) {
        return list == null ? List.of() : list;
    }
}

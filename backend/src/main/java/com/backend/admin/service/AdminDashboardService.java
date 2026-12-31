package com.backend.admin.service;

import com.backend.admin.model.DashboardOverview;
import com.backend.constant.SubSkillConstants;
import com.backend.document.ConversationDocument;
import com.backend.document.UserProfileDocument;
import com.backend.repository.ConversationRepository;
import com.backend.repository.UserProfileRepository;
import com.backend.repository.VirtualCharacterRepository;
import com.backend.user.document.UserAccountDocument;
import com.backend.user.repository.UserAccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 后台仪表盘聚合服务（多用户聚合，演示级数据量）。
 *
 * <p>数据获取策略：conversation / user_profile / user_account 全量
 * {@code findAll()} 后内存聚合，避免为演示规模引入复杂聚合管道。
 *
 * <p>只输出平台级聚合指标，不读取、不输出任何用户私密对话内容或社交关系数据。
 *
 * <p>子技能均值 = 各用户画像中非 null 均值再取平均，样本数 = 各用户样本数之和；
 * 成长区 = 当前连续天数求和、最佳连续取最大值、徽章数求和。
 * 容错约定：evaluation/messages/origin 等字段可为 null；origin 为 null/空白按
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
    private final UserProfileRepository userProfileRepo;
    private final VirtualCharacterRepository virtualCharacterRepo;
    private final UserAccountRepository userAccountRepo;

    /** 仪表盘总览。 */
    public DashboardOverview overview() {
        List<UserAccountDocument> users = nullSafe(userAccountRepo.findAll());
        List<ConversationDocument> conversations = nullSafe(conversationRepo.findAll());
        List<UserProfileDocument> profiles = nullSafe(userProfileRepo.findAll());

        DashboardOverview overview = new DashboardOverview();
        overview.setCounts(buildCounts(users, conversations));
        overview.setScore(buildScore(conversations));
        overview.setSubSkills(buildSubSkills(profiles));
        overview.setGrowth(buildGrowth(profiles));
        return overview;
    }

    // ──── 统计卡 ────

    private DashboardOverview.Counts buildCounts(List<UserAccountDocument> users,
                                                 List<ConversationDocument> conversations) {
        long usersTotal = 0;
        long usersEnabled = 0;
        for (UserAccountDocument u : users) {
            if (u == null) {
                continue;
            }
            usersTotal++;
            if (u.isEnabled()) {
                usersEnabled++;
            }
        }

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
        return new DashboardOverview.Counts(total, scored, total - scored,
                originSimulation, originOffline,
                virtualCharacterRepo.count(), usersTotal, usersEnabled);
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

    /** 16 项子技能全列出（跨用户聚合）；无画像或无样本时 avg=null、sampleCount=0。 */
    private List<DashboardOverview.SubSkillStat> buildSubSkills(List<UserProfileDocument> profiles) {
        Map<String, Double> sums = new HashMap<>();
        Map<String, Integer> avgCounts = new HashMap<>();
        Map<String, Integer> sampleCounts = new HashMap<>();

        for (UserProfileDocument profile : profiles) {
            if (profile == null) {
                continue;
            }
            Map<String, Integer> averages = profile.getSubSkillAverages();
            if (averages != null) {
                for (SubSkillConstants.SubSkill subSkill : SubSkillConstants.ALL) {
                    Integer v = averages.get(subSkill.key());
                    if (v != null) {
                        sums.merge(subSkill.key(), v.doubleValue(), Double::sum);
                        avgCounts.merge(subSkill.key(), 1, Integer::sum);
                    }
                }
            }
            Map<String, Integer> counts = profile.getSubSkillSampleCount();
            if (counts != null) {
                for (SubSkillConstants.SubSkill subSkill : SubSkillConstants.ALL) {
                    Integer c = counts.get(subSkill.key());
                    if (c != null) {
                        sampleCounts.merge(subSkill.key(), c, Integer::sum);
                    }
                }
            }
        }

        List<DashboardOverview.SubSkillStat> stats = new ArrayList<>(SubSkillConstants.ALL.size());
        for (SubSkillConstants.SubSkill subSkill : SubSkillConstants.ALL) {
            int count = avgCounts.getOrDefault(subSkill.key(), 0);
            Integer avg = count == 0 ? null
                    : (int) Math.round(sums.getOrDefault(subSkill.key(), 0.0) / count);
            stats.add(new DashboardOverview.SubSkillStat(
                    subSkill.key(), subSkill.cnName(), subSkill.dimension(),
                    avg, sampleCounts.getOrDefault(subSkill.key(), 0)));
        }
        return stats;
    }

    // ──── 成长区 ────

    private DashboardOverview.Growth buildGrowth(List<UserProfileDocument> profiles) {
        int streakDays = 0;
        int bestStreak = 0;
        int badgesCount = 0;
        for (UserProfileDocument profile : profiles) {
            if (profile == null) {
                continue;
            }
            streakDays += Math.max(0, profile.getStreakDays());
            bestStreak = Math.max(bestStreak, profile.getBestStreak());
            badgesCount += profile.getBadges() == null ? 0 : profile.getBadges().size();
        }
        return new DashboardOverview.Growth(streakDays, bestStreak, badgesCount);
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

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
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 运营活跃度分析服务（只读聚合，仅输出平台级匿名指标）。
 *
 * <p>口径说明：
 * <ul>
 *   <li>访问活跃（active）：统计窗口内有任一行为事件（登录/训练/计划/周报等）的去重用户数；</li>
 *   <li>训练活跃（training）：窗口内完成≥1 场已评分训练（session_scored）的去重用户数；</li>
 *   <li>历史行为由 {@code UserEventBackfill} 从会话时间回填，上线后的行为由服务端实时记录。</li>
 * </ul>
 * 隐私边界：只读事件元数据与会话的 theme/personality/score/createdAt，不读取消息内容、评分评语、
 * 联系人或关系数据；聚合结果不下钻到个体。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AnalyticsService {

    private final UserAccountRepository userRepo;
    private final ConversationRepository conversationRepo;
    private final UserEventRepository eventRepo;

    // ───────────────────────── 1. 总览 ─────────────────────────

    /** 活跃度总览：窗口默认 30 天，范围 1~180 天。 */
    public AnalyticsOverview overview(Integer daysParam) {
        int days = clamp(daysParam == null ? 30 : daysParam, 1, 180);
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        LocalDate startDate = today.minusDays(days - 1);
        LocalDateTime rangeStart = startDate.atStartOfDay();
        // 最近 30 天活跃口径需要至少 30 天事件，即使查询窗口更短
        LocalDate fetchStartDate = today.minusDays(Math.max(days, 30) - 1);

        List<UserAccountDocument> users = nullSafe(userRepo.findAll());
        List<ConversationDocument> conversations = nullSafe(conversationRepo.findAll());
        List<UserEventDocument> events = validEvents(
                nullSafe(eventRepo.findByCreatedAtGreaterThanEqualOrderByCreatedAtAsc(fetchStartDate.atStartOfDay())),
                now);

        AnalyticsOverview result = new AnalyticsOverview();
        result.setDays(days);

        AnalyticsOverview.Summary summary = new AnalyticsOverview.Summary();
        Map<LocalDate, Long> newByDay = new HashMap<>();
        long total = 0;
        long enabled = 0;
        long newUsers = 0;
        for (UserAccountDocument u : users) {
            if (u == null) {
                continue;
            }
            total++;
            if (u.isEnabled()) {
                enabled++;
            }
            LocalDateTime created = u.getCreatedAt();
            if (created != null && !created.isBefore(rangeStart) && !created.isAfter(now)) {
                newUsers++;
                newByDay.merge(created.toLocalDate(), 1L, Long::sum);
            }
        }
        summary.setTotalUsers(total);
        summary.setEnabledUsers(enabled);
        summary.setNewUsers(newUsers);
        summary.setActive(summarizeActive(events, null, today));
        summary.setTraining(summarizeActive(events, UserEventTypes.SESSION_SCORED, today));

        long sessionsTotal = 0;
        long sessionsScored = 0;
        long scoreSum = 0;
        for (ConversationDocument c : conversations) {
            if (c == null || c.getCreatedAt() == null) {
                continue;
            }
            if (c.getCreatedAt().isBefore(rangeStart) || c.getCreatedAt().isAfter(now)) {
                continue;
            }
            sessionsTotal++;
            if (c.getScore() != null) {
                sessionsScored++;
                scoreSum += c.getScore();
            }
        }
        summary.setSessionsTotal(sessionsTotal);
        summary.setSessionsScored(sessionsScored);
        summary.setOverallAvgScore(sessionsScored > 0 ? round2((double) scoreSum / sessionsScored) : null);
        result.setSummary(summary);

        // 日序列：注册 / 活跃（任一事件）/ 训练（已评分）
        Map<LocalDate, Set<Long>> activeByDay = new HashMap<>();
        Map<LocalDate, Set<Long>> trainingByDay = new HashMap<>();
        for (UserEventDocument e : events) {
            LocalDate d = e.getCreatedAt().toLocalDate();
            if (d.isBefore(startDate) || d.isAfter(today)) {
                continue;
            }
            activeByDay.computeIfAbsent(d, k -> new HashSet<>()).add(e.getUserId());
            if (UserEventTypes.SESSION_SCORED.equals(e.getEvent())) {
                trainingByDay.computeIfAbsent(d, k -> new HashSet<>()).add(e.getUserId());
            }
        }
        List<AnalyticsOverview.DailyPoint> daily = new ArrayList<>();
        for (LocalDate d = startDate; !d.isAfter(today); d = d.plusDays(1)) {
            Set<Long> active = activeByDay.getOrDefault(d, Set.of());
            Set<Long> training = trainingByDay.getOrDefault(d, Set.of());
            daily.add(new AnalyticsOverview.DailyPoint(
                    d.toString(),
                    newByDay.getOrDefault(d, 0L),
                    active.size(),
                    training.size()));
        }
        result.setDaily(daily);
        return result;
    }

    /** 按给定事件过滤统计今日/近 7 日/近 30 日去重活跃用户数；filter 为 null 表示任意事件。 */
    private static AnalyticsOverview.ActiveUsers summarizeActive(List<UserEventDocument> events, String eventFilter, LocalDate today) {
        LocalDate start7 = today.minusDays(6);
        LocalDate start30 = today.minusDays(29);
        Set<Long> todaySet = new HashSet<>();
        Set<Long> weekSet = new HashSet<>();
        Set<Long> monthSet = new HashSet<>();
        for (UserEventDocument e : events) {
            if (eventFilter != null && !eventFilter.equals(e.getEvent())) {
                continue;
            }
            LocalDate d = e.getCreatedAt().toLocalDate();
            if (d.isBefore(start30) || d.isAfter(today)) {
                continue;
            }
            Long uid = e.getUserId();
            monthSet.add(uid);
            if (!d.isBefore(start7)) {
                weekSet.add(uid);
            }
            if (d.equals(today)) {
                todaySet.add(uid);
            }
        }
        return new AnalyticsOverview.ActiveUsers(todaySet.size(), weekSet.size(), monthSet.size());
    }

    // ───────────────────────── 2. 激活漏斗 ─────────────────────────

    /**
     * 新用户激活漏斗：窗口内注册的用户 → 首场开始 → 首场评分 → 7 日内第二场 → 注册次周仍训练。
     * days 默认 90，范围 1~365。
     */
    public AnalyticsFunnel funnel(Integer daysParam) {
        int days = clamp(daysParam == null ? 90 : daysParam, 1, 365);
        LocalDateTime cutoff = LocalDateTime.now().minusDays(days);

        List<UserAccountDocument> cohort = new ArrayList<>();
        for (UserAccountDocument u : nullSafe(userRepo.findAll())) {
            if (u == null || u.getId() == null || u.getCreatedAt() == null) {
                continue;
            }
            if (!u.getCreatedAt().isBefore(cutoff)) {
                cohort.add(u);
            }
        }
        List<Long> ids = cohort.stream().map(UserAccountDocument::getId).toList();
        Map<Long, List<UserEventDocument>> eventsByUser = new HashMap<>();
        if (!ids.isEmpty()) {
            for (UserEventDocument e : validEvents(
                    nullSafe(eventRepo.findByUserIdInOrderByCreatedAtAsc(ids)), LocalDateTime.now())) {
                eventsByUser.computeIfAbsent(e.getUserId(), k -> new ArrayList<>()).add(e);
            }
        }

        long started = 0;
        long scored = 0;
        long secondWithin7 = 0;
        long retainedWeek2 = 0;

        for (UserAccountDocument u : cohort) {
            List<UserEventDocument> events = eventsByUser.getOrDefault(u.getId(), List.of());
            List<LocalDateTime> starts = new ArrayList<>();
            List<LocalDateTime> scores = new ArrayList<>();
            for (UserEventDocument e : events) {
                LocalDateTime t = e.getCreatedAt();
                if (UserEventTypes.SESSION_START.equals(e.getEvent())) {
                    starts.add(t);
                } else if (UserEventTypes.SESSION_SCORED.equals(e.getEvent())) {
                    scores.add(t);
                }
            }
            starts.sort(Comparator.naturalOrder());
            scores.sort(Comparator.naturalOrder());

            if (!starts.isEmpty()) {
                started++;
            }
            if (!scores.isEmpty()) {
                scored++;
            }
            if (starts.size() >= 2 && !starts.get(1).isAfter(starts.get(0).plusDays(7))) {
                secondWithin7++;
            }
            LocalDateTime week2Start = u.getCreatedAt().plusDays(7);
            LocalDateTime week2End = u.getCreatedAt().plusDays(14);
            boolean inWeek2 = scores.stream().anyMatch(t -> !t.isBefore(week2Start) && t.isBefore(week2End));
            if (inWeek2) {
                retainedWeek2++;
            }
        }

        long registered = cohort.size();
        AnalyticsFunnel result = new AnalyticsFunnel();
        result.setDays(days);
        result.setCohortSize(registered);
        List<AnalyticsFunnel.Step> steps = new ArrayList<>();
        steps.add(step("registered", "注册用户", registered, registered, null));
        steps.add(step("first_session", "已开始首场训练", started, registered, registered));
        steps.add(step("first_scored", "首场获得评分", scored, registered, started));
        steps.add(step("second_session_7d", "7 日内开启第二场", secondWithin7, registered, scored));
        steps.add(step("retained_week2", "注册次周仍训练", retainedWeek2, registered, secondWithin7));
        result.setSteps(steps);
        return result;
    }

    private static AnalyticsFunnel.Step step(String key, String label, long count,
                                             long registered, Long previous) {
        Double rate = registered > 0 ? round4((double) count / registered) : null;
        Double stepRate = null;
        if (previous != null) {
            stepRate = previous > 0 ? round4((double) count / previous) : null;
        }
        return new AnalyticsFunnel.Step(key, label, count, rate, stepRate);
    }

    // ───────────────────────── 3. 留存矩阵 ─────────────────────────

    /**
     * 按注册周分组的周留存矩阵：weeks 默认 8，范围 1~26。
     * 每格 = 该注册周用户在该偏移周内至少完成 1 场已评分训练的比例。
     */
    public AnalyticsRetention retention(Integer weeksParam) {
        int weeks = clamp(weeksParam == null ? 8 : weeksParam, 1, 26);
        LocalDate today = LocalDate.now();
        LocalDate currentWeekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate firstWeekStart = currentWeekStart.minusWeeks(weeks - 1);

        Map<LocalDate, List<Long>> cohortUsers = new HashMap<>();
        for (UserAccountDocument u : nullSafe(userRepo.findAll())) {
            if (u == null || u.getId() == null || u.getCreatedAt() == null) {
                continue;
            }
            LocalDate regWeek = u.getCreatedAt().toLocalDate()
                    .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            if (regWeek.isBefore(firstWeekStart) || regWeek.isAfter(currentWeekStart)) {
                continue;
            }
            cohortUsers.computeIfAbsent(regWeek, k -> new ArrayList<>()).add(u.getId());
        }

        Map<Long, Set<LocalDate>> trainedDays = new HashMap<>();
        for (UserEventDocument e : nullSafe(eventRepo.findByEventOrderByCreatedAtAsc(UserEventTypes.SESSION_SCORED))) {
            if (e == null || e.getUserId() == null || e.getCreatedAt() == null) {
                continue;
            }
            if (e.getCreatedAt().isBefore(firstWeekStart.atStartOfDay())) {
                continue;
            }
            trainedDays.computeIfAbsent(e.getUserId(), k -> new HashSet<>()).add(e.getCreatedAt().toLocalDate());
        }

        List<AnalyticsRetention.Cohort> cohorts = new ArrayList<>();
        for (int i = weeks - 1; i >= 0; i--) {
            LocalDate weekStart = currentWeekStart.minusWeeks(i);
            List<Long> ids = cohortUsers.getOrDefault(weekStart, List.of());
            long registered = ids.size();
            int maxOffset = (int) ChronoUnit.WEEKS.between(weekStart, currentWeekStart);

            AnalyticsRetention.Cohort cohort = new AnalyticsRetention.Cohort();
            cohort.setWeek(weekStart.toString());
            cohort.setRegistered(registered);
            List<AnalyticsRetention.Cell> cells = new ArrayList<>();
            for (int offset = 0; offset <= maxOffset; offset++) {
                LocalDate ws = weekStart.plusWeeks(offset);
                LocalDate we = ws.plusWeeks(1);
                long active = 0;
                for (Long uid : ids) {
                    Set<LocalDate> days = trainedDays.get(uid);
                    if (days == null || days.isEmpty()) {
                        continue;
                    }
                    boolean hit = days.stream().anyMatch(d -> !d.isBefore(ws) && d.isBefore(we));
                    if (hit) {
                        active++;
                    }
                }
                Double rate = registered > 0 ? round4((double) active / registered) : null;
                cells.add(new AnalyticsRetention.Cell(offset, active, rate));
            }
            cohort.setCells(cells);
            cohorts.add(cohort);
        }

        AnalyticsRetention result = new AnalyticsRetention();
        result.setWeeks(weeks);
        result.setCohorts(cohorts);
        return result;
    }

    // ───────────────────────── 4. 内容表现与回访 ─────────────────────────

    /**
     * 主题 / 性格维度的场次、评分与 7 日回访率；days 默认 30，范围 1~180。
     */
    public AnalyticsContent content(Integer daysParam) {
        int days = clamp(daysParam == null ? 30 : daysParam, 1, 180);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime cutoff = LocalDate.now().minusDays(days - 1).atStartOfDay();
        LocalDateTime followCutoff = now.minusDays(7);

        List<ConversationDocument> all = new ArrayList<>();
        Map<Long, List<LocalDateTime>> timesByUser = new HashMap<>();
        for (ConversationDocument c : nullSafe(conversationRepo.findAll())) {
            if (c == null || c.getCreatedAt() == null) {
                continue;
            }
            all.add(c);
            if (c.getUserId() != null) {
                timesByUser.computeIfAbsent(c.getUserId(), k -> new ArrayList<>()).add(c.getCreatedAt());
            }
        }
        for (List<LocalDateTime> times : timesByUser.values()) {
            times.sort(Comparator.naturalOrder());
        }

        Map<String, Acc> themeAcc = new LinkedHashMap<>();
        Map<String, Acc> personalityAcc = new LinkedHashMap<>();
        for (ConversationDocument c : all) {
            LocalDateTime created = c.getCreatedAt();
            if (created.isBefore(cutoff) || created.isAfter(now)) {
                continue;
            }
            boolean eligible = !created.isAfter(followCutoff);
            boolean followed = eligible && hasLaterSessionWithin7Days(c, timesByUser.get(c.getUserId()));
            String theme = textOr(c.getTheme(), "未分类");
            String personality = textOr(c.getPersonality(), "未分类");
            themeAcc.computeIfAbsent(theme, k -> new Acc(k)).add(c, eligible, followed);
            personalityAcc.computeIfAbsent(personality, k -> new Acc(k)).add(c, eligible, followed);
        }

        AnalyticsContent result = new AnalyticsContent();
        result.setDays(days);
        result.setThemes(toItems(themeAcc));
        result.setPersonalities(toItems(personalityAcc));
        return result;
    }

    /** 是否存在该用户在此会话开始后 7 天内开启的另一场训练。 */
    private static boolean hasLaterSessionWithin7Days(ConversationDocument conv, List<LocalDateTime> sortedTimes) {
        if (sortedTimes == null || sortedTimes.isEmpty()) {
            return false;
        }
        LocalDateTime start = conv.getCreatedAt();
        LocalDateTime deadline = start.plusDays(7);
        for (LocalDateTime t : sortedTimes) {
            if (t.isAfter(start) && !t.isAfter(deadline)) {
                return true;
            }
        }
        return false;
    }

    private static List<AnalyticsContent.Item> toItems(Map<String, Acc> map) {
        List<AnalyticsContent.Item> items = new ArrayList<>();
        for (Acc a : map.values()) {
            AnalyticsContent.Item item = new AnalyticsContent.Item();
            item.setName(a.name);
            item.setSessions(a.sessions);
            item.setScored(a.scored);
            item.setAvgScore(a.scored > 0 ? round2((double) a.scoreSum / a.scored) : null);
            item.setEligibleSessions(a.eligible);
            item.setFollowedSessions(a.followed);
            item.setFollowup7dRate(a.eligible > 0 ? round4((double) a.followed / a.eligible) : null);
            items.add(item);
        }
        items.sort(Comparator.comparingLong(AnalyticsContent.Item::getSessions).reversed()
                .thenComparing(AnalyticsContent.Item::getName));
        return items;
    }

    private static final class Acc {
        private final String name;
        private long sessions;
        private long scored;
        private long scoreSum;
        private long eligible;
        private long followed;

        private Acc(String name) {
            this.name = name;
        }

        private void add(ConversationDocument c, boolean eligibleSession, boolean followedSession) {
            sessions++;
            if (c.getScore() != null) {
                scored++;
                scoreSum += c.getScore();
            }
            if (eligibleSession) {
                eligible++;
                if (followedSession) {
                    followed++;
                }
            }
        }
    }

    // ───────────────────────── 工具 ─────────────────────────

    private static List<UserEventDocument> validEvents(List<UserEventDocument> raw, LocalDateTime now) {
        List<UserEventDocument> out = new ArrayList<>();
        for (UserEventDocument e : raw) {
            if (e == null || e.getUserId() == null || e.getEvent() == null || e.getCreatedAt() == null) {
                continue;
            }
            if (e.getCreatedAt().isAfter(now)) {
                continue;
            }
            out.add(e);
        }
        return out;
    }

    private static String textOr(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private static double round4(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }

    private static <T> List<T> nullSafe(List<T> list) {
        return list == null ? List.of() : list;
    }
}

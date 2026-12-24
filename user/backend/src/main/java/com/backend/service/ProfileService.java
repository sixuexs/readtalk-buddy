package com.backend.service;

import com.backend.entity.SimulationSessionEntity;
import com.backend.entity.UserProfileEntity;
import com.backend.model.ApiException;
import com.backend.repository.SimulationSessionRepository;
import com.backend.repository.UserProfileRepository;
import com.backend.util.Params;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

// 用户档案 / 能力画像聚合（五维均分、子技能均分与样本数、徽章、streak、证据链、周目标）
@Service
public class ProfileService {

    public static final int DEFAULT_USER_ID = 1;

    private final UserProfileRepository userProfileRepository;
    private final SimulationSessionRepository sessionRepository;
    private final JsonUtil jsonUtil;

    public ProfileService(UserProfileRepository userProfileRepository,
                          SimulationSessionRepository sessionRepository,
                          JsonUtil jsonUtil) {
        this.userProfileRepository = userProfileRepository;
        this.sessionRepository = sessionRepository;
        this.jsonUtil = jsonUtil;
    }

    /** 聚合结果（全部来自已评分会话） */
    public record Agg(
            Map<String, Integer> dims,
            int overallScore,
            int totalSessions,
            Map<String, Integer> subAverages,
            Map<String, Integer> subCounts,
            int streakDays,
            int bestStreak,
            String lastActiveDate,
            List<Map<String, Object>> scoreHistory,
            List<Map<String, Object>> evidence
    ) {
    }

    // ──────────────────────── 聚合计算 ────────────────────────

    public Agg computeAgg(List<SimulationSessionEntity> scored) {
        long sumClarity = 0;
        long sumLogicality = 0;
        long sumEmpathy = 0;
        long sumInteractivity = 0;
        long sumRelaxation = 0;
        long sumScore = 0;
        int dimCount = 0;

        Map<String, long[]> subStat = new LinkedHashMap<>();
        for (String key : SubSkillConstants.KEYS) {
            subStat.put(key, new long[]{0L, 0L});
        }

        List<Map<String, Object>> scoreHistory = new ArrayList<>();
        List<Map<String, Object>> evidence = new ArrayList<>();
        Set<LocalDate> activeDates = new TreeSet<>();

        for (SimulationSessionEntity s : scored) {
            Map<String, Object> ev = jsonUtil.readMap(s.getEvaluationJson());
            int clarity = Params.intOf(ev.get("clarity"), 0);
            int logicality = Params.intOf(ev.get("logicality"), 0);
            int empathy = Params.intOf(ev.get("empathyListening"), 0);
            int interactivity = Params.intOf(ev.get("interactivity"), 0);
            int relaxation = Params.intOf(ev.get("relaxation"), 0);
            if (ev.containsKey("clarity")) {
                sumClarity += clarity;
                sumLogicality += logicality;
                sumEmpathy += empathy;
                sumInteractivity += interactivity;
                sumRelaxation += relaxation;
                dimCount++;
            }
            int score = s.getScore() == null ? 0 : s.getScore();
            sumScore += score;

            Map<String, Object> subScores = jsonUtil.readMap(s.getSubScoresJson());
            for (String key : SubSkillConstants.KEYS) {
                Object v = subScores.get(key);
                if (v instanceof Number num) {
                    long[] st = subStat.get(key);
                    st[0] += num.intValue();
                    st[1]++;
                }
            }

            long scoredAt = s.getScoredAt() != null
                    ? s.getScoredAt()
                    : (s.getLastActivity() != null ? s.getLastActivity() : System.currentTimeMillis());
            String scoredIso = Params.iso(scoredAt);
            activeDates.add(Instant.ofEpochMilli(scoredAt).atZone(ZoneId.systemDefault()).toLocalDate());

            Map<String, Object> hist = new LinkedHashMap<>();
            hist.put("sessionId", s.getSessionId());
            hist.put("theme", s.getTheme());
            hist.put("score", score);
            hist.put("clarity", clarity);
            hist.put("logicality", logicality);
            hist.put("empathyListening", empathy);
            hist.put("interactivity", interactivity);
            hist.put("relaxation", relaxation);
            hist.put("scoredAt", scoredIso);
            scoreHistory.add(hist);

            Object evListObj = ev.get("evidence");
            if (evListObj instanceof List<?> evList) {
                for (Object o : evList) {
                    if (o instanceof Map<?, ?> m) {
                        Map<String, Object> item = new LinkedHashMap<>();
                        for (Map.Entry<?, ?> e : m.entrySet()) {
                            item.put(String.valueOf(e.getKey()), e.getValue());
                        }
                        item.put("sessionId", s.getSessionId());
                        item.put("theme", s.getTheme());
                        item.put("scoredAt", scoredIso);
                        evidence.add(item);
                    }
                }
            }
        }

        int total = scored.size();
        Map<String, Integer> dims = new LinkedHashMap<>();
        dims.put("clarity", dimCount == 0 ? 0 : (int) Math.round(sumClarity / (double) dimCount));
        dims.put("logicality", dimCount == 0 ? 0 : (int) Math.round(sumLogicality / (double) dimCount));
        dims.put("empathyListening", dimCount == 0 ? 0 : (int) Math.round(sumEmpathy / (double) dimCount));
        dims.put("interactivity", dimCount == 0 ? 0 : (int) Math.round(sumInteractivity / (double) dimCount));
        dims.put("relaxation", dimCount == 0 ? 0 : (int) Math.round(sumRelaxation / (double) dimCount));
        int overall = total == 0 ? 0 : (int) Math.round(sumScore / (double) total);

        Map<String, Integer> subAverages = new LinkedHashMap<>();
        Map<String, Integer> subCounts = new LinkedHashMap<>();
        for (String key : SubSkillConstants.KEYS) {
            long[] st = subStat.get(key);
            subCounts.put(key, (int) st[1]);
            subAverages.put(key, st[1] == 0 ? null : (int) Math.round(st[0] / (double) st[1]));
        }

        List<LocalDate> dates = new ArrayList<>(activeDates);
        int best = 0;
        int run = 0;
        LocalDate prev = null;
        for (LocalDate d : dates) {
            if (prev != null && d.equals(prev.plusDays(1))) {
                run++;
            } else {
                run = 1;
            }
            best = Math.max(best, run);
            prev = d;
        }
        int streak = 0;
        if (!dates.isEmpty()) {
            LocalDate today = LocalDate.now();
            LocalDate last = dates.get(dates.size() - 1);
            if (last.equals(today) || last.equals(today.minusDays(1))) {
                streak = 1;
                LocalDate cur = last;
                for (int i = dates.size() - 2; i >= 0; i--) {
                    if (dates.get(i).equals(cur.minusDays(1))) {
                        streak++;
                        cur = dates.get(i);
                    } else {
                        break;
                    }
                }
            }
        }
        String lastActive = dates.isEmpty() ? null : dates.get(dates.size() - 1).toString();

        // 证据按最新在前返回
        Collections.reverse(evidence);

        return new Agg(dims, overall, total, subAverages, subCounts, streak, best, lastActive, scoreHistory, evidence);
    }

    // ──────────────────────── 对外查询 ────────────────────────

    @Transactional(readOnly = true)
    public Map<String, Object> getFullProfile(int userId) {
        UserProfileEntity user = userProfileRepository.findById(userId).orElseGet(() -> defaultUser(userId));
        Agg agg = computeAgg(sessionRepository.findByScoreIsNotNullOrderByScoredAtAsc());
        return buildProfileMap(user, agg);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> evidence(String subSkill, int limit) {
        Agg agg = computeAgg(sessionRepository.findByScoreIsNotNullOrderByScoredAtAsc());
        int max = limit <= 0 ? 20 : Math.min(limit, 100);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> item : agg.evidence()) {
            if (Params.notBlank(subSkill) && !subSkill.equals(String.valueOf(item.get("subSkill")))) {
                continue;
            }
            items.add(item);
            if (items.size() >= max) {
                break;
            }
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("items", items);
        return res;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> stats() {
        Agg agg = computeAgg(sessionRepository.findByScoreIsNotNullOrderByScoredAtAsc());
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("subSkillAverages", agg.subAverages());
        res.put("subSkillSampleCount", agg.subCounts());
        String badgesJson = userProfileRepository.findById(DEFAULT_USER_ID)
                .map(UserProfileEntity::getBadgesJson).orElse(null);
        res.put("badges", jsonUtil.readMapList(badgesJson));
        res.put("streakDays", agg.streakDays());
        res.put("bestStreak", agg.bestStreak());
        res.put("totalSessions", agg.totalSessions());
        res.put("overallScore", agg.overallScore());
        return res;
    }

    @Transactional(readOnly = true)
    public Integer subSkillAverage(String key) {
        Agg agg = computeAgg(sessionRepository.findByScoreIsNotNullOrderByScoredAtAsc());
        return agg.subAverages().get(key);
    }

    // ──────────────────────── 档案更新 ────────────────────────

    @Transactional
    public Map<String, Object> updateProfile(Map<String, Object> body) {
        int userId = Params.intOf(body.get("userId"), DEFAULT_USER_ID);
        UserProfileEntity user = userProfileRepository.findById(userId).orElseGet(() -> defaultUser(userId));
        if (body.containsKey("displayName")) {
            user.setDisplayName(Params.str(body.get("displayName"), user.getDisplayName()));
        }
        if (body.containsKey("biography")) {
            user.setBiography(Params.str(body.get("biography"), ""));
        }
        if (body.containsKey("status")) {
            user.setStatus(Params.str(body.get("status"), ""));
        }
        if (body.containsKey("avatar")) {
            user.setAvatar(Params.str(body.get("avatar"), user.getAvatar()));
        }
        if (body.containsKey("personality")) {
            user.setPersonality(Params.str(body.get("personality"), user.getPersonality()));
        }
        if (body.containsKey("interests")) {
            List<String> list = Params.strList(body.get("interests"));
            user.getInterests().clear();
            user.getInterests().addAll(list);
        }
        if (body.containsKey("labels")) {
            List<String> list = Params.strList(body.get("labels"));
            user.getLabels().clear();
            user.getLabels().addAll(list);
        }
        userProfileRepository.save(user);
        return getFullProfile(userId);
    }

    @Transactional
    public Map<String, Object> updateWeeklyGoals(Map<String, Object> body) {
        int userId = Params.intOf(body.get("userId"), DEFAULT_USER_ID);
        UserProfileEntity user = userProfileRepository.findById(userId)
                .orElseThrow(() -> new ApiException(404, "用户不存在"));
        List<String> goals = jsonUtil.readStringList(user.getWeeklyGoalsJson());

        List<Boolean> status = new ArrayList<>();
        if (body.get("status") instanceof List<?> raw) {
            for (Object o : raw) {
                status.add(Boolean.TRUE.equals(o) || "true".equalsIgnoreCase(String.valueOf(o)));
            }
        }
        int size = goals.isEmpty() ? status.size() : goals.size();
        while (status.size() < size) {
            status.add(false);
        }
        if (status.size() > size) {
            status = new ArrayList<>(status.subList(0, size));
        }

        List<Map<String, Object>> submissions = jsonUtil.readMapList(user.getWeeklyGoalSubmissionsJson());
        if (body.get("submissions") instanceof List<?> rawSubs) {
            for (Object o : rawSubs) {
                if (o instanceof Map<?, ?> m) {
                    String text = Params.str(m.get("text"), "").trim();
                    if (text.isEmpty()) {
                        continue;
                    }
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("index", Params.intOf(m.get("index"), 0));
                    item.put("text", text);
                    item.put("at", Instant.now().toString());
                    submissions.add(item);
                }
            }
        }

        user.setWeeklyGoalsStatusJson(jsonUtil.write(status));
        user.setWeeklyGoalSubmissionsJson(jsonUtil.write(submissions));
        userProfileRepository.save(user);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("saved", true);
        res.put("weeklyGoalsStatus", status);
        res.put("weeklyGoalSubmissions", submissions);
        return res;
    }

    // ──────────────────────── 徽章 / 文案刷新 ────────────────────────

    @Transactional
    public void refreshAll() {
        UserProfileEntity user = userProfileRepository.findById(DEFAULT_USER_ID).orElse(null);
        if (user == null) {
            return;
        }
        List<SimulationSessionEntity> scored = sessionRepository.findByScoreIsNotNullOrderByScoredAtAsc();
        Agg agg = computeAgg(scored);
        refreshBadges(user, scored, agg);
        refreshAssessment(user, agg);
        userProfileRepository.save(user);
    }

    @Transactional
    public Map<String, Object> assess() {
        refreshAll();
        Map<String, Object> profile = getFullProfile(DEFAULT_USER_ID);
        Map<String, Object> res = new LinkedHashMap<>();
        boolean hasData = Params.intOf(profile.get("totalSessions"), 0) > 0;
        res.put("status", hasData ? "ok" : "no_data");
        res.put("overallScore", profile.get("overallScore"));
        res.put("totalSessions", profile.get("totalSessions"));
        res.put("assessment", profile.get("assessment"));
        res.put("topStrengths", profile.get("topStrengths"));
        res.put("topWeaknesses", profile.get("topWeaknesses"));
        res.put("improvementPlan", profile.get("improvementPlan"));
        res.put("weeklyGoals", profile.get("weeklyGoals"));
        return res;
    }

    private void refreshBadges(UserProfileEntity user, List<SimulationSessionEntity> scored, Agg agg) {
        List<Map<String, Object>> existing = jsonUtil.readMapList(user.getBadgesJson());
        Map<String, Map<String, Object>> byKey = new LinkedHashMap<>();
        for (Map<String, Object> b : existing) {
            Object key = b.get("subSkill");
            if (key != null) {
                byKey.put(String.valueOf(key), b);
            }
        }
        List<Map<String, Object>> badges = new ArrayList<>();
        for (String key : SubSkillConstants.KEYS) {
            int count = agg.subCounts().getOrDefault(key, 0);
            Integer avg = agg.subAverages().get(key);
            if (count < 2 || avg == null) {
                continue;
            }
            int level = avg >= 90 ? 2 : avg >= 80 ? 1 : 0;
            if (level == 0) {
                continue;
            }
            Map<String, Object> badge = byKey.get(key);
            if (badge == null) {
                badge = new LinkedHashMap<>();
                badge.put("subSkill", key);
                badge.put("level", level);
                badge.put("achievedAt", firstReachDate(scored, key, 80));
                if (level >= 2) {
                    badge.put("lastUpgradedAt", firstReachDate(scored, key, 90));
                }
            } else {
                int oldLevel = Params.intOf(badge.get("level"), 0);
                if (level > oldLevel) {
                    badge.put("level", level);
                    badge.put("lastUpgradedAt", firstReachDate(scored, key, 90));
                }
            }
            badges.add(badge);
        }
        user.setBadgesJson(jsonUtil.write(badges));
    }

    private String firstReachDate(List<SimulationSessionEntity> scored, String subSkill, int threshold) {
        for (SimulationSessionEntity s : scored) {
            Map<String, Object> subScores = jsonUtil.readMap(s.getSubScoresJson());
            Object v = subScores.get(subSkill);
            if (v instanceof Number num && num.intValue() >= threshold) {
                long ts = s.getScoredAt() != null ? s.getScoredAt()
                        : (s.getLastActivity() != null ? s.getLastActivity() : System.currentTimeMillis());
                return Params.iso(ts);
            }
        }
        return Instant.now().toString();
    }

    private void refreshAssessment(UserProfileEntity user, Agg agg) {
        List<String> observed = new ArrayList<>();
        for (String key : SubSkillConstants.KEYS) {
            if (agg.subCounts().getOrDefault(key, 0) > 0 && agg.subAverages().get(key) != null) {
                observed.add(key);
            }
        }

        List<String> strengths = new ArrayList<>();
        List<String> weaknesses = new ArrayList<>();
        List<String> goals = new ArrayList<>();
        String assessment;
        String plan;

        if (agg.totalSessions() == 0 || observed.isEmpty()) {
            assessment = "还没有足够的评分记录，先完成一场情景模拟吧。";
            plan = "完成 2 场情景模拟并评分后，系统会为你生成个性化提升计划。";
            goals.add("完成 1 场情景模拟并评分");
        } else {
            List<String> byAvgAsc = new ArrayList<>(observed);
            byAvgAsc.sort(Comparator.comparingInt(k -> agg.subAverages().get(k)));
            List<String> weakKeys = new ArrayList<>(byAvgAsc.subList(0, Math.min(3, byAvgAsc.size())));
            List<String> strongKeys = new ArrayList<>(byAvgAsc);
            Collections.reverse(strongKeys);
            strongKeys = strongKeys.subList(0, Math.min(3, strongKeys.size()));

            for (String k : strongKeys) {
                strengths.add("「" + SubSkillConstants.cnName(k) + "」表现稳定（均分 " + agg.subAverages().get(k) + "）");
            }
            for (String k : weakKeys) {
                weaknesses.add("「" + SubSkillConstants.cnName(k) + "」仍有提升空间（均分 " + agg.subAverages().get(k) + "）");
            }

            String w1 = weakKeys.get(0);
            String w2 = weakKeys.size() > 1 ? weakKeys.get(1) : w1;
            String w3 = weakKeys.size() > 2 ? weakKeys.get(2) : w2;
            int w1Avg = agg.subAverages().get(w1);

            assessment = "你已完成 " + agg.totalSessions() + " 场对话评分，综合得分 " + agg.overallScore()
                    + " 分。当前优势集中在" + joinQuoted(strongKeys, 2) + "，最值得优先突破的是"
                    + joinQuoted(weakKeys, 2) + "。";
            plan = "本周建议优先安排「" + SubSkillConstants.cnName(w1) + "」的专项模拟练习，并在真实对话中完成 2~3 次「"
                    + SubSkillConstants.cnName(w2) + "」打卡；每次评分后回看证据卡，把改写句用进下一轮对话。";

            goals.add("完成 2 次「" + SubSkillConstants.cnName(w1) + "」专项模拟，子技能分达到 "
                    + Math.min(92, w1Avg + 10) + " 分以上");
            goals.add("在真实对话中完成 3 次「" + SubSkillConstants.cnName(w2) + "」打卡并写下复盘");
            goals.add("每天记录 1 次对话复盘，留意「" + SubSkillConstants.cnName(w3) + "」的表现");
        }

        user.setAssessment(assessment);
        user.setTopStrengthsJson(jsonUtil.write(strengths));
        user.setTopWeaknessesJson(jsonUtil.write(weaknesses));
        user.setImprovementPlan(plan);
        user.setWeeklyGoalsJson(jsonUtil.write(goals));

        // 目标数量未变时保留用户已有打卡进度，避免刷新评分把打卡状态清空
        List<Boolean> oldStatus = jsonUtil.readBoolList(user.getWeeklyGoalsStatusJson());
        if (oldStatus.size() != goals.size()) {
            List<Boolean> status = new ArrayList<>();
            for (int i = 0; i < goals.size(); i++) {
                status.add(false);
            }
            user.setWeeklyGoalsStatusJson(jsonUtil.write(status));
        }
    }

    // ──────────────────────── 内部工具 ────────────────────────

    private Map<String, Object> buildProfileMap(UserProfileEntity user, Agg agg) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("userId", user.getUserId());
        res.put("displayName", nvl(user.getDisplayName()));
        res.put("biography", nvl(user.getBiography()));
        res.put("status", nvl(user.getStatus()));
        res.put("avatar", nvl(user.getAvatar()));
        res.put("personality", nvl(user.getPersonality()));
        res.put("interests", new ArrayList<>(user.getInterests()));
        res.put("labels", new ArrayList<>(user.getLabels()));

        res.put("avgClarity", agg.dims().get("clarity"));
        res.put("avgLogicality", agg.dims().get("logicality"));
        res.put("avgEmpathyListening", agg.dims().get("empathyListening"));
        res.put("avgInteractivity", agg.dims().get("interactivity"));
        res.put("avgRelaxation", agg.dims().get("relaxation"));
        res.put("overallScore", agg.overallScore());
        res.put("totalSessions", agg.totalSessions());

        res.put("subSkillAverages", agg.subAverages());
        res.put("subSkillSampleCount", agg.subCounts());
        res.put("badges", jsonUtil.readMapList(user.getBadgesJson()));
        res.put("streakDays", agg.streakDays());
        res.put("bestStreak", agg.bestStreak());
        if (agg.lastActiveDate() != null) {
            res.put("lastActiveDate", agg.lastActiveDate());
        }

        res.put("assessment", nvl(user.getAssessment()));
        res.put("topStrengths", jsonUtil.readStringList(user.getTopStrengthsJson()));
        res.put("topWeaknesses", jsonUtil.readStringList(user.getTopWeaknessesJson()));
        res.put("improvementPlan", nvl(user.getImprovementPlan()));
        List<String> weeklyGoals = jsonUtil.readStringList(user.getWeeklyGoalsJson());
        res.put("weeklyGoals", weeklyGoals);
        List<Boolean> weeklyStatus = jsonUtil.readBoolList(user.getWeeklyGoalsStatusJson());
        res.put("weeklyGoalsStatus", alignStatus(weeklyStatus, weeklyGoals.size()));
        res.put("weeklyGoalSubmissions", jsonUtil.readMapList(user.getWeeklyGoalSubmissionsJson()));
        res.put("scoreHistory", agg.scoreHistory());
        return res;
    }

    private List<Boolean> alignStatus(List<Boolean> status, int size) {
        List<Boolean> aligned = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            aligned.add(i < status.size() && Boolean.TRUE.equals(status.get(i)));
        }
        return aligned;
    }

    private String joinQuoted(List<String> keys, int count) {
        StringBuilder sb = new StringBuilder();
        int limit = Math.min(count, keys.size());
        for (int i = 0; i < limit; i++) {
            if (i > 0) {
                sb.append("、");
            }
            sb.append("「").append(SubSkillConstants.cnName(keys.get(i))).append("」");
        }
        return sb.length() == 0 ? "（暂无）" : sb.toString();
    }

    private UserProfileEntity defaultUser(int userId) {
        UserProfileEntity u = new UserProfileEntity();
        u.setUserId(userId);
        u.setDisplayName("书友" + userId);
        u.setBiography("");
        u.setStatus("");
        u.setAvatar("🐱");
        u.setPersonality(SubSkillConstants.PERSONALITIES.get(0));
        return u;
    }

    private String nvl(String s) {
        return s == null ? "" : s;
    }
}

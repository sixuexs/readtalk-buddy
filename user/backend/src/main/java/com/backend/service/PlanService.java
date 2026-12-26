package com.backend.service;

import com.backend.entity.DemoDocumentEntity;
import com.backend.entity.SimulationSessionEntity;
import com.backend.model.ApiException;
import com.backend.repository.DemoDocumentRepository;
import com.backend.repository.SimulationSessionRepository;
import com.backend.util.Params;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.IsoFields;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// 提升计划：当前计划、任务打卡、今日推荐、周报采纳与下周草稿、子技能趋势
@Service
public class PlanService {

    public static final String DOC_PLAN = "plan_current";
    public static final String DOC_REPORTS = "reports";

    private static final List<String> DEFAULT_FOCUS = List.of(
            "filler_control", "less_hedging", "emotion_naming", "active_questioning", "point_first");
    private static final List<String> DETAIL_WORDS = List.of(
            "今天", "昨天", "刚才", "当时", "对方", "我说", "我们", "因为", "然后", "感觉", "场景",
            "书友", "聊到", "提到", "同事", "朋友", "开会", "群里");

    private final DemoDocumentRepository documentRepository;
    private final SimulationSessionRepository sessionRepository;
    private final ProfileService profileService;
    private final JsonUtil jsonUtil;

    public PlanService(DemoDocumentRepository documentRepository,
                       SimulationSessionRepository sessionRepository,
                       ProfileService profileService,
                       JsonUtil jsonUtil) {
        this.documentRepository = documentRepository;
        this.sessionRepository = sessionRepository;
        this.profileService = profileService;
        this.jsonUtil = jsonUtil;
    }

    private record Week(String key, LocalDate start, LocalDate end, String dueAt) {
    }

    private Week weekOf(LocalDate day) {
        LocalDate start = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate end = start.plusDays(6);
        String key = String.format("%d-W%02d",
                day.get(IsoFields.WEEK_BASED_YEAR), day.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR));
        String dueAt = end.atTime(23, 59, 59).atZone(ZoneId.systemDefault()).toInstant().toString();
        return new Week(key, start, end, dueAt);
    }

    private Week nextWeekOf(String weekKey) {
        LocalDate monday = LocalDate.parse(weekKey + "-1", DateTimeFormatter.ISO_WEEK_DATE);
        return weekOf(monday.plusWeeks(1));
    }

    // ──────────────────────── 当前计划 ────────────────────────

    @Transactional
    public Map<String, Object> current() {
        List<SimulationSessionEntity> scored = sessionRepository.findByScoreIsNotNullOrderByScoredAtAsc();
        int total = scored.size();
        boolean insufficient = total == 0;

        Map<String, Object> plan = readDocMap(DOC_PLAN);
        String currentWeekKey = weekOf(LocalDate.now()).key();
        if (plan != null && !currentWeekKey.equals(plan.get("weekKey"))) {
            // 跨周懒切换：旧计划由新一周计划替代
            plan = null;
        }
        if (plan == null && !insufficient) {
            plan = generatePlan("auto", scored);
            writeDoc(DOC_PLAN, plan);
        }

        List<Map<String, Object>> reports = readDocList(DOC_REPORTS);
        Map<String, Object> lastReport = reports.isEmpty() ? null : reports.get(0);

        Map<String, Object> stats = profileService.stats();
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("generating", false);
        res.put("insufficientData", insufficient);
        res.put("plan", plan);
        res.put("lastReport", lastReport);
        res.put("recommendation", buildRecommendation(plan, null, scored));
        res.put("stats", stats);
        return res;
    }

    @Transactional
    public Map<String, Object> regenerate() {
        List<SimulationSessionEntity> scored = sessionRepository.findByScoreIsNotNullOrderByScoredAtAsc();
        Map<String, Object> res = new LinkedHashMap<>();
        if (scored.isEmpty()) {
            res.put("status", "insufficient_data");
            res.put("plan", null);
            return res;
        }
        Map<String, Object> plan = generatePlan("manual", scored);
        writeDoc(DOC_PLAN, plan);
        res.put("status", "ok");
        res.put("plan", plan);
        return res;
    }

    // ──────────────────────── 任务提交 ────────────────────────

    @Transactional
    public Map<String, Object> submitTask(String taskId, Map<String, Object> body) {
        Map<String, Object> plan = readDocMap(DOC_PLAN);
        if (plan == null) {
            throw new ApiException(404, "当前没有进行中的训练计划");
        }
        List<Map<String, Object>> tasks = taskList(plan);
        Map<String, Object> task = null;
        for (Map<String, Object> t : tasks) {
            if (taskId.equals(String.valueOf(t.get("id")))) {
                task = t;
                break;
            }
        }
        if (task == null) {
            throw new ApiException(404, "任务不存在");
        }
        String text = Params.str(body.get("text"), "").trim();
        if (text.isEmpty()) {
            throw new ApiException(400, "打卡内容不能为空");
        }

        List<Map<String, Object>> submissions = new ArrayList<>();
        if (task.get("submissions") instanceof List<?> raw) {
            for (Object o : raw) {
                if (o instanceof Map<?, ?> m) {
                    Map<String, Object> copied = new LinkedHashMap<>();
                    for (Map.Entry<?, ?> e : m.entrySet()) {
                        copied.put(String.valueOf(e.getKey()), e.getValue());
                    }
                    submissions.add(copied);
                }
            }
        }

        int remaining = Math.max(0, 3 - submissions.size());
        String status = Params.str(task.get("status"), "pending");
        boolean accepted = false;
        String feedback;

        if ("done".equals(status)) {
            feedback = "这个任务已经完成啦，继续保持！";
        } else if (remaining <= 0) {
            feedback = "本任务的 3 次提交机会已用完，去情景模拟里继续练习吧。";
        } else {
            int len = text.length();
            boolean hasDetail = len >= 30 || (len >= 18 && Params.containsAny(text, DETAIL_WORDS));
            accepted = len >= 10 && hasDetail;
            if (accepted) {
                feedback = "打卡通过！你记录了具体的情境和做法，复盘很有价值，进度 +1。";
            } else if (len < 10) {
                feedback = "内容有点短。试着写清「当时的情境 + 你具体怎么做的 + 对方的反应」，至少 10 个字哦。";
            } else {
                feedback = "再补充一点具体细节吧：当时和谁、聊了什么、你说了哪句话，这样复盘更有价值。";
            }
        }

        Map<String, Object> submission = new LinkedHashMap<>();
        submission.put("text", text);
        submission.put("aiFeedback", feedback);
        submission.put("accepted", accepted);
        submission.put("at", Instant.now().toString());
        submissions.add(submission);

        if (accepted) {
            int target = Params.intOf(task.get("target"), 1);
            int progress = Math.min(target, Params.intOf(task.get("progress"), 0) + 1);
            task.put("progress", progress);
            task.put("status", progress >= target ? "done" : "in_progress");
        }
        task.put("submissions", submissions);
        writeDoc(DOC_PLAN, plan);

        int progress = Params.intOf(task.get("progress"), 0);
        String newStatus = Params.str(task.get("status"), "pending");
        int remainingAfter = Math.max(0, 3 - submissions.size());
        boolean locked = remainingAfter == 0 || "done".equals(newStatus);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("accepted", accepted);
        res.put("aiFeedback", feedback);
        res.put("progress", progress);
        res.put("status", newStatus);
        res.put("locked", locked);
        res.put("remaining", remainingAfter);
        return res;
    }

    // ──────────────────────── 推荐训练 ────────────────────────

    @Transactional(readOnly = true)
    public Map<String, Object> recommendation(String subSkill) {
        List<SimulationSessionEntity> scored = sessionRepository.findByScoreIsNotNullOrderByScoredAtAsc();
        Map<String, Object> plan = readDocMap(DOC_PLAN);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("recommendation", buildRecommendation(plan, subSkill, scored));
        return res;
    }

    private Map<String, Object> buildRecommendation(Map<String, Object> plan, String subSkill,
                                                    List<SimulationSessionEntity> scored) {
        String key = SubSkillConstants.isValidSubSkill(subSkill) ? subSkill : null;

        if (key == null && plan != null) {
            for (String focus : focusSubSkills(plan)) {
                if (SubSkillConstants.isValidSubSkill(focus)) {
                    key = focus;
                    break;
                }
            }
        }
        if (key == null && !scored.isEmpty()) {
            ProfileService.Agg agg = profileService.computeAgg(scored);
            List<String> observed = new ArrayList<>();
            for (String k : SubSkillConstants.KEYS) {
                if (agg.subCounts().getOrDefault(k, 0) > 0 && agg.subAverages().get(k) != null) {
                    observed.add(k);
                }
            }
            observed.sort(Comparator.comparingInt(k -> agg.subAverages().get(k)));
            if (!observed.isEmpty()) {
                key = observed.get(0);
            }
        }
        if (key == null) {
            key = "active_questioning";
        }

        SubSkillConstants.RecommendTemplate rec = SubSkillConstants.RECOMMEND.get(key);
        String taskId = null;
        if (plan != null) {
            String fallbackId = null;
            for (Map<String, Object> t : taskList(plan)) {
                if (key.equals(String.valueOf(t.get("subSkill")))) {
                    String id = String.valueOf(t.get("id"));
                    if (fallbackId == null) {
                        fallbackId = id;
                    }
                    if (!"done".equals(String.valueOf(t.get("status")))) {
                        taskId = id;
                        break;
                    }
                }
            }
            if (taskId == null) {
                taskId = fallbackId;
            }
        }

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("subSkill", key);
        map.put("cnName", SubSkillConstants.cnName(key));
        map.put("theme", rec.theme());
        map.put("personality", rec.personality());
        map.put("feed", rec.feed());
        map.put("taskId", taskId);
        map.put("summary", rec.summary());
        return map;
    }

    // ──────────────────────── 周报 ────────────────────────

    @Transactional(readOnly = true)
    public Map<String, Object> reports(int limit) {
        List<Map<String, Object>> reports = readDocList(DOC_REPORTS);
        reports.sort((a, b) -> String.valueOf(b.get("weekKey")).compareTo(String.valueOf(a.get("weekKey"))));
        int max = limit <= 0 ? 8 : Math.min(limit, 50);
        List<Map<String, Object>> items = reports.size() > max ? new ArrayList<>(reports.subList(0, max)) : reports;
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("items", items);
        return res;
    }

    @Transactional
    public Map<String, Object> adopt(String weekKey) {
        List<Map<String, Object>> reports = readDocList(DOC_REPORTS);
        Map<String, Object> report = findReport(reports, weekKey);
        if (report == null) {
            throw new ApiException(404, "周报不存在");
        }
        Object draftObj = report.get("nextWeekDraft");
        if (!(draftObj instanceof Map<?, ?> draft)) {
            Map<String, Object> res = new LinkedHashMap<>();
            res.put("adopted", false);
            res.put("message", "这份周报没有可采纳的下周计划");
            return res;
        }

        Week nextWeek = nextWeekOf(weekKey);
        List<Map<String, Object>> draftTasks = draft.get("tasks") == null
                ? new ArrayList<>()
                : jsonUtil.readMapList(jsonUtil.write(draft.get("tasks")));

        List<Map<String, Object>> tasks = new ArrayList<>();
        Set<String> focusSet = new LinkedHashSet<>();
        int idx = 0;
        for (Map<String, Object> t : draftTasks) {
            idx++;
            Map<String, Object> task = jsonUtil.readMap(jsonUtil.write(t));
            task.put("id", "task-" + nextWeek.key() + "-" + idx);
            task.put("progress", 0);
            task.put("status", "pending");
            task.put("submissions", new ArrayList<>());
            task.put("dueAt", nextWeek.dueAt());
            String subSkill = Params.str(task.get("subSkill"), "");
            if (SubSkillConstants.isValidSubSkill(subSkill)) {
                focusSet.add(subSkill);
            }
            tasks.add(task);
        }
        if (tasks.isEmpty()) {
            Map<String, Object> res = new LinkedHashMap<>();
            res.put("adopted", false);
            res.put("message", "下周草稿里没有任务");
            return res;
        }

        Map<String, Object> plan = new LinkedHashMap<>();
        String planId = "plan-" + nextWeek.key();
        plan.put("id", planId);
        plan.put("userId", ProfileService.DEFAULT_USER_ID);
        plan.put("weekKey", nextWeek.key());
        plan.put("weekStart", nextWeek.start().toString());
        plan.put("weekEnd", nextWeek.end().toString());
        plan.put("status", "active");
        plan.put("generatedBy", "adopted");
        Map<String, Object> diagnosis = new LinkedHashMap<>();
        diagnosis.put("focusSubSkills", new ArrayList<>(focusSet));
        diagnosis.put("summary", Params.str(draft.get("summary"), "根据周报建议生成的下周训练计划。"));
        plan.put("diagnosis", diagnosis);
        plan.put("tasks", tasks);
        plan.put("generatedAt", Instant.now().toString());
        writeDoc(DOC_PLAN, plan);

        report.put("adopted", true);
        writeDoc(DOC_REPORTS, reports);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("adopted", true);
        res.put("message", "已采纳为下周训练计划");
        return res;
    }

    @Transactional
    public Map<String, Object> draftRefresh(String weekKey) {
        List<Map<String, Object>> reports = readDocList(DOC_REPORTS);
        Map<String, Object> report = findReport(reports, weekKey);
        if (report == null) {
            throw new ApiException(404, "周报不存在");
        }
        List<SimulationSessionEntity> scored = sessionRepository.findByScoreIsNotNullOrderByScoredAtAsc();
        ProfileService.Agg agg = profileService.computeAgg(scored);
        Week week = weekOf(LocalDate.parse(weekKey + "-1", DateTimeFormatter.ISO_WEEK_DATE));
        report.put("nextWeekDraft", buildDraft(agg, week));
        writeDoc(DOC_REPORTS, reports);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("status", "ok");
        return res;
    }

    /** 生成（或覆盖）某一周的周报，供 /api/plan/reports/generate 与种子数据使用 */
    @Transactional
    public Map<String, Object> generateReport(String weekKey) {
        Week week;
        if (Params.notBlank(weekKey)) {
            Week parsed;
            try {
                parsed = weekOf(LocalDate.parse(weekKey + "-1", DateTimeFormatter.ISO_WEEK_DATE));
            } catch (Exception e) {
                throw new ApiException(400, "weekKey 格式应为 2026-W30");
            }
            week = parsed;
        } else {
            week = weekOf(LocalDate.now());
        }

        List<SimulationSessionEntity> scored = sessionRepository.findByScoreIsNotNullOrderByScoredAtAsc();
        List<SimulationSessionEntity> inWeek = new ArrayList<>();
        for (SimulationSessionEntity s : scored) {
            long ts = s.getScoredAt() != null ? s.getScoredAt()
                    : (s.getLastActivity() != null ? s.getLastActivity() : 0L);
            LocalDate day = Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).toLocalDate();
            if (!day.isBefore(week.start()) && !day.isAfter(week.end())) {
                inWeek.add(s);
            }
        }
        if (inWeek.isEmpty()) {
            throw new ApiException(400, "这一周还没有已评分的模拟记录，先完成一场情景模拟吧");
        }

        ProfileService.Agg agg = profileService.computeAgg(inWeek);
        Map<String, Object> report = buildReport(week, agg, inWeek);

        List<Map<String, Object>> reports = readDocList(DOC_REPORTS);
        reports.removeIf(r -> week.key().equals(String.valueOf(r.get("weekKey"))));
        reports.add(report);
        writeDoc(DOC_REPORTS, reports);
        return report;
    }

    private Map<String, Object> buildReport(Week week, ProfileService.Agg agg, List<SimulationSessionEntity> inWeek) {
        List<String> observed = new ArrayList<>();
        for (String key : SubSkillConstants.KEYS) {
            if (agg.subCounts().getOrDefault(key, 0) > 0 && agg.subAverages().get(key) != null) {
                observed.add(key);
            }
        }
        observed.sort(Comparator.comparingInt(k -> agg.subAverages().get(k)));
        List<String> weak = new ArrayList<>(observed.subList(0, Math.min(2, observed.size())));
        List<String> strong = new ArrayList<>(observed);
        Collections.reverse(strong);
        strong = new ArrayList<>(strong.subList(0, Math.min(2, strong.size())));

        List<String> highlights = new ArrayList<>();
        for (String key : strong) {
            highlights.add("「" + SubSkillConstants.cnName(key) + "」均分 " + agg.subAverages().get(key) + "，是本周最稳的表达动作");
        }
        List<String> issues = new ArrayList<>();
        for (String key : weak) {
            issues.add("「" + SubSkillConstants.cnName(key) + "」均分 " + agg.subAverages().get(key) + "，换到陌生场景容易掉");
        }
        List<String> suggestions = new ArrayList<>();
        for (String key : weak) {
            SubSkillConstants.RecommendTemplate rec = SubSkillConstants.RECOMMEND.get(key);
            suggestions.add("「" + SubSkillConstants.cnName(key) + "」：" + (rec == null ? "" : rec.summary()));
        }

        Map<String, Object> dims = new LinkedHashMap<>();
        dims.put("clarity", agg.dims().get("clarity"));
        dims.put("logicality", agg.dims().get("logicality"));
        dims.put("empathyListening", agg.dims().get("empathyListening"));
        dims.put("interactivity", agg.dims().get("interactivity"));
        dims.put("relaxation", agg.dims().get("relaxation"));

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("overallScore", agg.overallScore());
        stats.put("totalSessions", inWeek.size());
        stats.put("dimensions", dims);

        String summary = "本周完成 " + inWeek.size() + " 场情景模拟，综合 " + agg.overallScore() + " 分。"
                + (observed.isEmpty() ? "评分样本还不足以形成稳定结论，下周先把对话量补起来。"
                : "表达支点是「" + SubSkillConstants.cnName(strong.get(0)) + "」，优先补强的是「"
                + SubSkillConstants.cnName(weak.get(0)) + "」。");

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("id", "report-" + week.key());
        report.put("weekKey", week.key());
        report.put("weekStart", week.start().toString());
        report.put("weekEnd", week.end().toString());
        report.put("generatedAt", Instant.now().toString());
        report.put("summary", summary);
        report.put("stats", stats);
        report.put("highlights", highlights);
        report.put("issues", issues);
        report.put("suggestions", suggestions);
        report.put("adopted", false);
        report.put("nextWeekDraft", buildDraft(agg, week));
        return report;
    }

    /** 下周草稿：一场专项模拟 + 一次实战打卡 */
    private Map<String, Object> buildDraft(ProfileService.Agg agg, Week week) {
        List<String> focus = pickFocus(agg);
        Week nextWeek = weekOf(week.start().plusWeeks(1));

        String f0 = focus.get(0);
        String f1 = focus.size() > 1 ? focus.get(1) : f0;
        int f0Avg = agg.subAverages().get(f0) == null ? 60 : agg.subAverages().get(f0);
        int minScore = Math.min(92, f0Avg + 12);
        SubSkillConstants.RecommendTemplate rec0 = SubSkillConstants.RECOMMEND.get(f0);

        List<Map<String, Object>> tasks = new ArrayList<>();
        Map<String, Object> sim = new LinkedHashMap<>();
        sim.put("id", "draft-task-1");
        sim.put("type", "simulation");
        sim.put("subSkill", f0);
        sim.put("title", "专项练习：" + SubSkillConstants.cnName(f0));
        sim.put("instruction", "进入情景模拟，选择「" + rec0.theme() + "」，性格选「" + rec0.personality()
                + "」，专注练习「" + SubSkillConstants.cnName(f0) + "」，争取子技能分达到 " + minScore + " 分以上。");
        sim.put("successCriteria", "完成 1 次专项模拟并在「" + SubSkillConstants.cnName(f0) + "」上达到 " + minScore + " 分");
        sim.put("verifyMode", "auto");
        Map<String, Object> rule = new LinkedHashMap<>();
        rule.put("kind", "session_subskill_min");
        rule.put("subSkill", f0);
        rule.put("minScore", minScore);
        sim.put("autoRule", rule);
        sim.put("target", 1);
        sim.put("progress", 0);
        sim.put("status", "pending");
        sim.put("whyRefs", evidenceRefs(agg, f0, 2));
        sim.put("dueAt", nextWeek.dueAt());
        tasks.add(sim);

        Map<String, Object> real = new LinkedHashMap<>();
        real.put("id", "draft-task-2");
        real.put("type", "realworld");
        real.put("subSkill", f1);
        real.put("title", "实战打卡：" + SubSkillConstants.cnName(f1));
        real.put("instruction", "在真实对话中刻意练习「" + SubSkillConstants.cnName(f1)
                + "」，完成 3 次打卡：写清当时的情境、你的做法和对方的反应。");
        real.put("successCriteria", "完成 3 次打卡，每次不少于 10 字并包含具体情境");
        real.put("verifyMode", "evidence");
        real.put("autoRule", null);
        real.put("target", 3);
        real.put("progress", 0);
        real.put("status", "pending");
        real.put("whyRefs", evidenceRefs(agg, f1, 2));
        real.put("dueAt", nextWeek.dueAt());
        tasks.add(real);

        Map<String, Object> draft = new LinkedHashMap<>();
        draft.put("summary", "基于最新评分（综合 " + agg.overallScore() + " 分，共 " + agg.totalSessions()
                + " 场），下周建议聚焦「" + SubSkillConstants.cnName(f0) + "」与「" + SubSkillConstants.cnName(f1)
                + "」，继续用小目标练习巩固。");
        draft.put("tasks", tasks);
        return draft;
    }

    // ──────────────────────── 子技能趋势 ────────────────────────

    @Transactional(readOnly = true)
    public Map<String, Object> subskillTrend(String subSkill, int limit) {
        List<Map<String, Object>> points = new ArrayList<>();
        if (SubSkillConstants.isValidSubSkill(subSkill)) {
            List<SimulationSessionEntity> scored = sessionRepository.findByScoreIsNotNullOrderByScoredAtAsc();
            for (SimulationSessionEntity s : scored) {
                Map<String, Object> subScores = jsonUtil.readMap(s.getSubScoresJson());
                Object v = subScores.get(subSkill);
                if (v instanceof Number num) {
                    long scoredAt = s.getScoredAt() != null
                            ? s.getScoredAt()
                            : (s.getLastActivity() != null ? s.getLastActivity() : System.currentTimeMillis());
                    Map<String, Object> point = new LinkedHashMap<>();
                    point.put("sessionId", s.getSessionId());
                    point.put("theme", s.getTheme());
                    point.put("score", num.intValue());
                    point.put("scoredAt", Params.iso(scoredAt));
                    points.add(point);
                }
            }
        }
        int max = limit <= 0 ? 10 : Math.min(limit, 50);
        if (points.size() > max) {
            points = new ArrayList<>(points.subList(points.size() - max, points.size()));
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("subSkill", subSkill);
        res.put("points", points);
        return res;
    }

    // ──────────────────────── 评分回销 ────────────────────────

    @Transactional
    public void onSessionScored(SimulationSessionEntity session) {
        Map<String, Object> plan = readDocMap(DOC_PLAN);
        if (plan == null) {
            return;
        }
        Map<String, Object> subScores = jsonUtil.readMap(session.getSubScoresJson());
        boolean changed = false;
        for (Map<String, Object> task : taskList(plan)) {
            if (!"auto".equals(String.valueOf(task.get("verifyMode")))
                    || "done".equals(String.valueOf(task.get("status")))) {
                continue;
            }
            Object ruleObj = task.get("autoRule");
            if (ruleObj instanceof Map<?, ?> rule) {
                String kind = Params.str(rule.get("kind"), "");
                String subSkill = Params.str(rule.get("subSkill"), "");
                if ("session_subskill_min".equals(kind)) {
                    Object v = subScores.get(subSkill);
                    int minScore = Params.intOf(rule.get("minScore"), 70);
                    if (v instanceof Number num && num.intValue() >= minScore) {
                        task.put("progress", Params.intOf(task.get("target"), 1));
                        task.put("status", "done");
                        changed = true;
                    }
                } else if ("focus_session_count".equals(kind)) {
                    if (subSkill.equals(session.getFocusSubSkill())) {
                        int target = Params.intOf(rule.get("target"), Params.intOf(task.get("target"), 1));
                        int progress = Math.min(target, Params.intOf(task.get("progress"), 0) + 1);
                        task.put("progress", progress);
                        task.put("status", progress >= target ? "done" : "in_progress");
                        changed = true;
                    }
                }
            } else if (session.getPrescriptionTaskId() != null
                    && session.getPrescriptionTaskId().equals(String.valueOf(task.get("id")))) {
                task.put("progress", Params.intOf(task.get("target"), 1));
                task.put("status", "done");
                changed = true;
            }
        }
        if (changed) {
            writeDoc(DOC_PLAN, plan);
        }
    }

    // ──────────────────────── 计划生成 ────────────────────────

    public Map<String, Object> generatePlan(String generatedBy, List<SimulationSessionEntity> scored) {
        ProfileService.Agg agg = profileService.computeAgg(scored);
        Week week = weekOf(LocalDate.now());
        List<String> focus = pickFocus(agg);

        List<Map<String, Object>> tasks = new ArrayList<>();
        for (String key : focus) {
            SubSkillConstants.RecommendTemplate rec = SubSkillConstants.RECOMMEND.get(key);
            Integer avg = agg.subAverages().get(key);
            int minScore = avg == null ? 70 : Math.min(92, avg + 10);

            Map<String, Object> task = new LinkedHashMap<>();
            task.put("id", "task-" + week.key() + "-" + key + "-sim");
            task.put("type", "simulation");
            task.put("subSkill", key);
            task.put("title", "专项练习：" + SubSkillConstants.cnName(key));
            task.put("instruction", "进入情景模拟，选择「" + rec.theme() + "」，性格选「" + rec.personality()
                    + "」，专注练习「" + SubSkillConstants.cnName(key) + "」，争取子技能分达到 " + minScore + " 分以上。");
            task.put("successCriteria", "完成 1 次专项模拟并在「" + SubSkillConstants.cnName(key) + "」上达到 " + minScore + " 分");
            task.put("verifyMode", "auto");
            Map<String, Object> rule = new LinkedHashMap<>();
            rule.put("kind", "session_subskill_min");
            rule.put("subSkill", key);
            rule.put("minScore", minScore);
            task.put("autoRule", rule);
            task.put("target", 1);
            task.put("progress", 0);
            task.put("status", "pending");
            task.put("submissions", new ArrayList<>());
            task.put("whyRefs", evidenceRefs(agg, key, 2));
            task.put("dueAt", week.dueAt());
            tasks.add(task);
        }

        String f0 = focus.get(0);
        String f1 = focus.size() > 1 ? focus.get(1) : f0;

        Map<String, Object> realTask = new LinkedHashMap<>();
        realTask.put("id", "task-" + week.key() + "-" + f0 + "-real");
        realTask.put("type", "realworld");
        realTask.put("subSkill", f0);
        realTask.put("title", "实战打卡：" + SubSkillConstants.cnName(f0));
        realTask.put("instruction", "在真实对话中刻意练习「" + SubSkillConstants.cnName(f0)
                + "」，完成 3 次打卡：写清当时的情境、你的做法和对方的反应。");
        realTask.put("successCriteria", "完成 3 次打卡，每次不少于 10 字并包含具体情境");
        realTask.put("verifyMode", "evidence");
        realTask.put("autoRule", null);
        realTask.put("target", 3);
        realTask.put("progress", 0);
        realTask.put("status", "pending");
        realTask.put("submissions", new ArrayList<>());
        realTask.put("whyRefs", evidenceRefs(agg, f0, 2));
        realTask.put("dueAt", week.dueAt());
        tasks.add(realTask);

        Map<String, Object> knowledgeTask = new LinkedHashMap<>();
        knowledgeTask.put("id", "task-" + week.key() + "-" + f1 + "-know");
        knowledgeTask.put("type", "knowledge");
        knowledgeTask.put("subSkill", f1);
        knowledgeTask.put("title", "知识卡片：" + SubSkillConstants.cnName(f1));
        knowledgeTask.put("instruction", "回顾「" + SubSkillConstants.cnName(f1) + "」的方法要点："
                + SubSkillConstants.RECOMMEND.get(f1).summary() + " 写下一次你准备如何在实际对话中运用。");
        knowledgeTask.put("successCriteria", "提交 1 次结合自身场景的运用计划");
        knowledgeTask.put("verifyMode", "evidence");
        knowledgeTask.put("autoRule", null);
        knowledgeTask.put("target", 1);
        knowledgeTask.put("progress", 0);
        knowledgeTask.put("status", "pending");
        knowledgeTask.put("submissions", new ArrayList<>());
        knowledgeTask.put("whyRefs", evidenceRefs(agg, f1, 2));
        knowledgeTask.put("dueAt", week.dueAt());
        tasks.add(knowledgeTask);

        Integer avg0 = agg.subAverages().get(f0);
        Integer avg1 = agg.subAverages().get(f1);
        String summary = "根据最近 " + agg.totalSessions() + " 场评分（综合 " + agg.overallScore() + " 分），当前最值得优先突破的是「"
                + SubSkillConstants.cnName(f0) + "」" + (avg0 == null ? "" : "（" + avg0 + " 分）")
                + "与「" + SubSkillConstants.cnName(f1) + "」" + (avg1 == null ? "" : "（" + avg1 + " 分）")
                + "。本周计划安排了专项模拟与实战打卡，建议按顺序完成。";

        Map<String, Object> diagnosis = new LinkedHashMap<>();
        diagnosis.put("focusSubSkills", focus);
        diagnosis.put("summary", summary);
        Map<String, Object> diagStats = new LinkedHashMap<>();
        diagStats.put("overallScore", agg.overallScore());
        diagStats.put("totalSessions", agg.totalSessions());
        diagnosis.put("stats", diagStats);
        List<Map<String, Object>> refs = new ArrayList<>();
        for (String key : focus) {
            refs.addAll(evidenceRefs(agg, key, 1));
        }
        diagnosis.put("evidenceRefs", refs);

        Map<String, Object> plan = new LinkedHashMap<>();
        plan.put("id", "plan-" + week.key());
        plan.put("userId", ProfileService.DEFAULT_USER_ID);
        plan.put("weekKey", week.key());
        plan.put("weekStart", week.start().toString());
        plan.put("weekEnd", week.end().toString());
        plan.put("status", "active");
        plan.put("generatedBy", generatedBy);
        plan.put("diagnosis", diagnosis);
        plan.put("tasks", tasks);
        plan.put("generatedAt", Instant.now().toString());
        return plan;
    }

    private List<String> pickFocus(ProfileService.Agg agg) {
        List<String> observed = new ArrayList<>();
        for (String key : SubSkillConstants.KEYS) {
            if (agg.subCounts().getOrDefault(key, 0) > 0 && agg.subAverages().get(key) != null) {
                observed.add(key);
            }
        }
        observed.sort(Comparator.comparingInt(k -> agg.subAverages().get(k)));
        List<String> focus = new ArrayList<>(observed.subList(0, Math.min(3, observed.size())));
        for (String def : DEFAULT_FOCUS) {
            if (focus.size() >= 3) {
                break;
            }
            if (!focus.contains(def)) {
                focus.add(def);
            }
        }
        return focus;
    }

    private List<Map<String, Object>> evidenceRefs(ProfileService.Agg agg, String subSkill, int limit) {
        List<Map<String, Object>> refs = new ArrayList<>();
        Set<String> seenSessions = new LinkedHashSet<>();
        for (Map<String, Object> item : agg.evidence()) {
            if (!subSkill.equals(String.valueOf(item.get("subSkill")))) {
                continue;
            }
            String sessionId = Params.strOrNull(item.get("sessionId"));
            if (sessionId == null || !seenSessions.add(sessionId)) {
                continue;
            }
            Map<String, Object> ref = new LinkedHashMap<>();
            ref.put("sessionId", sessionId);
            ref.put("subSkill", subSkill);
            refs.add(ref);
            if (refs.size() >= limit) {
                break;
            }
        }
        return refs;
    }

    // ──────────────────────── 文档读写 ────────────────────────

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> taskList(Map<String, Object> plan) {
        Object tasks = plan.get("tasks");
        if (tasks instanceof List<?> list) {
            return (List<Map<String, Object>>) list;
        }
        List<Map<String, Object>> created = new ArrayList<>();
        plan.put("tasks", created);
        return created;
    }

    private List<String> focusSubSkills(Map<String, Object> plan) {
        List<String> focus = new ArrayList<>();
        Object diag = plan.get("diagnosis");
        if (diag instanceof Map<?, ?> d && d.get("focusSubSkills") instanceof List<?> list) {
            for (Object o : list) {
                if (o != null) {
                    focus.add(String.valueOf(o));
                }
            }
        }
        return focus;
    }

    private Map<String, Object> findReport(List<Map<String, Object>> reports, String weekKey) {
        for (Map<String, Object> r : reports) {
            if (weekKey.equals(String.valueOf(r.get("weekKey")))) {
                return r;
            }
        }
        return null;
    }

    public Map<String, Object> readDocMap(String key) {
        return documentRepository.findById(key)
                .map(d -> jsonUtil.readMap(d.getContent()))
                .filter(m -> !m.isEmpty())
                .orElse(null);
    }

    public List<Map<String, Object>> readDocList(String key) {
        return documentRepository.findById(key)
                .map(d -> jsonUtil.readMapList(d.getContent()))
                .orElseGet(ArrayList::new);
    }

    public void writeDoc(String key, Object value) {
        DemoDocumentEntity doc = documentRepository.findById(key).orElseGet(() -> {
            DemoDocumentEntity d = new DemoDocumentEntity();
            d.setDocKey(key);
            return d;
        });
        doc.setContent(jsonUtil.write(value));
        documentRepository.save(doc);
    }
}

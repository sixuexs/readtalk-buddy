package com.backend.controller;

import com.backend.analytics.UserEventTypes;
import com.backend.analytics.service.UserEventService;
import com.backend.document.TrainingPlanDocument;
import com.backend.model.ApiResponse;
import com.backend.service.PlanService;
import com.backend.service.PlanService.PrescriptionResult;
import com.backend.user.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 训练计划端点（P2-6，设计文档 §7 / 施工单勘误 #7）。
 * <p>reports / adopt / draft-refresh 三端点在 P3-1/P3-2 补。userId 一律取自登录 token（UserContext）。
 */
@RestController
@RequestMapping("/api/plan")
@RequiredArgsConstructor
@Slf4j
public class PlanController {

    private final PlanService planService;
    private final UserEventService userEventService;

    /** 首屏聚合：先懒周切换；无 active 计划且样本足够时同步生成（单飞锁防并发）。 */
    @GetMapping("/current")
    public ApiResponse<?> current() {
        long userId = UserContext.currentUserId();
        planService.ensureWeekRollover(userId);
        Map<String, Object> data = new LinkedHashMap<>();
        boolean generating = false;
        boolean insufficientData = false;
        Optional<TrainingPlanDocument> planOpt = planService.activePlan(userId);
        if (planOpt.isEmpty()) {
            PrescriptionResult res = planService.generatePrescription(userId, "auto");
            switch (res.status()) {
                case "ok" -> planOpt = Optional.ofNullable(res.plan());
                case "generating" -> generating = true;
                case "insufficient_data" -> insufficientData = true;
                default -> log.warn("处方生成异常状态: {}", res.status());
            }
        }
        data.put("generating", generating);
        data.put("insufficientData", insufficientData);
        data.put("plan", planOpt.orElse(null));
        data.put("lastReport", planService.lastReport(userId)); // P3-1
        data.put("recommendation", planService.recommendation(userId));
        data.put("stats", planService.currentStats(userId));
        userEventService.record(userId, UserEventTypes.PLAN_VIEW, null);
        return ApiResponse.ok(data);
    }

    /** 手动重新生成计划（旧计划归档；前端弹窗已明示进度将归档）。 */
    @PostMapping("/regenerate")
    public ApiResponse<?> regenerate() {
        PrescriptionResult res = planService.generatePrescription(UserContext.currentUserId(), "manual");
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", res.status());
        data.put("plan", res.plan());
        return ApiResponse.ok(data);
    }

    /** evidence 类任务提交打卡 + AI 点评。任务不存在 → 404。 */
    @PostMapping("/tasks/{taskId}/submit")
    public ApiResponse<?> submit(@PathVariable String taskId, @RequestBody Map<String, Object> body) {
        String text = body.get("text") == null ? null : String.valueOf(body.get("text"));
        Map<String, Object> result = planService.submitTask(taskId, text);
        if (result == null) {
            return new ApiResponse<>(404, Map.of("message", "active plan or task not found"));
        }
        return ApiResponse.ok(result);
    }

    /** 今日推荐训练单点查询（前端直启模拟用）。subSkill 可选：任务卡按自身焦点取映射行。 */
    @GetMapping("/recommendation")
    public ApiResponse<?> recommendation(@RequestParam(required = false) String subSkill) {
        long userId = UserContext.currentUserId();
        planService.ensureWeekRollover(userId);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("recommendation", planService.recommendation(userId, subSkill));
        return ApiResponse.ok(data);
    }

    // ──── P3-1 / P3-2 周报 ────

    /** 周报历史（时间倒序，limit ≤50）。 */
    @GetMapping("/reports")
    public ApiResponse<?> reports(@RequestParam(defaultValue = "8") int limit) {
        long userId = UserContext.currentUserId();
        var items = planService.reports(userId, limit);
        if (items != null && !items.isEmpty()) {
            userEventService.record(userId, UserEventTypes.REPORT_VIEW, null);
        }
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("items", items);
        return ApiResponse.ok(data);
    }

    /** 采纳下周草稿（冻结快照；周切换据此实例化）。 */
    @PostMapping("/reports/{weekKey}/adopt")
    public ApiResponse<?> adopt(@PathVariable String weekKey) {
        long userId = UserContext.currentUserId();
        boolean ok = planService.adoptDraft(userId, weekKey);
        if (!ok) {
            return new ApiResponse<>(404, Map.of("message", "report or nextWeekDraft not found"));
        }
        userEventService.record(userId, UserEventTypes.PLAN_ADOPT, weekKey);
        return ApiResponse.ok(Map.of("adopted", true));
    }

    /** 重新生成下周草稿（复用最新统计；采纳态被清除）。 */
    @PostMapping("/reports/{weekKey}/draft-refresh")
    public ApiResponse<?> draftRefresh(@PathVariable String weekKey) {
        var res = planService.refreshDraft(UserContext.currentUserId(), weekKey);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", res.status());
        return ApiResponse.ok(data);
    }

    /** 子技能趋势序列（成长段折线；subSkill 非法 → 400）。 */
    @GetMapping("/subskill-trend")
    public ApiResponse<?> subskillTrend(@RequestParam String subSkill,
                                        @RequestParam(defaultValue = "10") int limit) {
        Map<String, Object> data = new LinkedHashMap<>();
        if (!com.backend.constant.SubSkillConstants.isValid(subSkill)) {
            return new ApiResponse<>(400, Map.of("message", "unknown subSkill: " + subSkill));
        }
        data.put("subSkill", subSkill);
        data.put("points", planService.subskillTrend(UserContext.currentUserId(), subSkill, limit));
        return ApiResponse.ok(data);
    }
}

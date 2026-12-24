package com.backend.controller;

import com.backend.model.ApiResponse;
import com.backend.service.PlanService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

// 提升计划 / 周报 / 任务打卡 / 子技能趋势接口：复用 PlanService
@RestController
@RequestMapping("/api/plan")
public class PlanController {

    private final PlanService planService;

    public PlanController(PlanService planService) {
        this.planService = planService;
    }

    /** 当前计划 + 最近周报 + 今日推荐 + 统计 */
    @GetMapping
    public ApiResponse<Map<String, Object>> current() {
        return ApiResponse.ok(planService.current());
    }

    /** 手动重新生成计划 */
    @PostMapping("/regenerate")
    public ApiResponse<Map<String, Object>> regenerate() {
        return ApiResponse.ok(planService.regenerate());
    }

    /** 任务打卡：{ text } */
    @PostMapping("/tasks/{taskId}/submit")
    public ApiResponse<Map<String, Object>> submit(@PathVariable String taskId,
                                                   @RequestBody(required = false) Map<String, Object> body) {
        return ApiResponse.ok(planService.submitTask(taskId, body == null ? new LinkedHashMap<>() : body));
    }

    /** 今日推荐训练（可按子技能指定） */
    @GetMapping("/recommendation")
    public ApiResponse<Map<String, Object>> recommendation(@RequestParam(required = false) String subSkill) {
        return ApiResponse.ok(planService.recommendation(subSkill));
    }

    /** 周报列表 */
    @GetMapping("/reports")
    public ApiResponse<Map<String, Object>> reports(@RequestParam(defaultValue = "8") int limit) {
        return ApiResponse.ok(planService.reports(limit));
    }

    /** 生成（或覆盖）某一周周报；不传 weekKey 则生成当周 */
    @PostMapping("/reports/generate")
    public ApiResponse<Map<String, Object>> generateReport(@RequestParam(required = false) String weekKey) {
        return ApiResponse.ok(planService.generateReport(weekKey));
    }

    /** 采纳周报里的下周草稿 */
    @PostMapping("/reports/{weekKey}/adopt")
    public ApiResponse<Map<String, Object>> adopt(@PathVariable String weekKey) {
        return ApiResponse.ok(planService.adopt(weekKey));
    }

    /** 刷新周报的下周草稿 */
    @PostMapping("/reports/{weekKey}/draft-refresh")
    public ApiResponse<Map<String, Object>> draftRefresh(@PathVariable String weekKey) {
        return ApiResponse.ok(planService.draftRefresh(weekKey));
    }

    /** 子技能分数趋势 */
    @GetMapping("/subskill-trend")
    public ApiResponse<Map<String, Object>> subskillTrend(@RequestParam String subSkill,
                                                          @RequestParam(defaultValue = "10") int limit) {
        return ApiResponse.ok(planService.subskillTrend(subSkill, limit));
    }
}

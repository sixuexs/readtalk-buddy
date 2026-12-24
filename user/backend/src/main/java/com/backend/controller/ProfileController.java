package com.backend.controller;

import com.backend.model.ApiResponse;
import com.backend.service.ProfileService;
import com.backend.service.SubSkillConstants;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 个人中心 / 能力画像接口：全部复用 ProfileService
@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    /** 完整档案 + 五维均分 + 子技能均分 + 徽章 + 周目标 */
    @GetMapping
    public ApiResponse<Map<String, Object>> profile(@RequestParam(required = false) Integer userId) {
        int id = userId == null ? ProfileService.DEFAULT_USER_ID : userId;
        return ApiResponse.ok(profileService.getFullProfile(id));
    }

    /** 更新基础档案（昵称 / 简介 / 状态 / 兴趣 / 标签 / 性格） */
    @PutMapping
    public ApiResponse<Map<String, Object>> update(@RequestBody(required = false) Map<String, Object> body) {
        return ApiResponse.ok(profileService.updateProfile(body == null ? new LinkedHashMap<>() : body));
    }

    @PostMapping
    public ApiResponse<Map<String, Object>> updateByPost(@RequestBody(required = false) Map<String, Object> body) {
        return update(body);
    }

    /** 画像统计（子技能均分与样本数、徽章、streak） */
    @GetMapping("/stats")
    public ApiResponse<Map<String, Object>> stats() {
        return ApiResponse.ok(profileService.stats());
    }

    /** 证据卡列表，可按子技能过滤 */
    @GetMapping("/evidence")
    public ApiResponse<Map<String, Object>> evidence(@RequestParam(required = false) String subSkill,
                                                     @RequestParam(defaultValue = "20") int limit) {
        return ApiResponse.ok(profileService.evidence(subSkill, limit));
    }

    /** 重新生成 AI 评语 / 优势 / 短板 / 提升计划 / 周目标 */
    @GetMapping("/assessment")
    public ApiResponse<Map<String, Object>> assessment() {
        return ApiResponse.ok(profileService.assess());
    }

    @PostMapping("/assessment")
    public ApiResponse<Map<String, Object>> refreshAssessment() {
        return ApiResponse.ok(profileService.assess());
    }

    /** 周目标打卡状态与复盘提交 */
    @PutMapping("/weekly-goals")
    public ApiResponse<Map<String, Object>> weeklyGoals(@RequestBody(required = false) Map<String, Object> body) {
        return ApiResponse.ok(profileService.updateWeeklyGoals(body == null ? new LinkedHashMap<>() : body));
    }

    /** 16 子技能词典 + 五维标签（前端做图例/筛选用） */
    @GetMapping("/subskills")
    public ApiResponse<Map<String, Object>> subSkills() {
        List<Map<String, Object>> items = new ArrayList<>();
        for (SubSkillConstants.SubSkillDef def : SubSkillConstants.ALL) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("key", def.key());
            item.put("cnName", def.cnName());
            item.put("dimension", def.dimension());
            item.put("dimensionLabel", SubSkillConstants.DIM_LABELS.getOrDefault(def.dimension(), ""));
            item.put("recommendTheme", SubSkillConstants.RECOMMEND.get(def.key()) == null
                    ? null : SubSkillConstants.RECOMMEND.get(def.key()).theme());
            items.add(item);
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("items", items);
        res.put("dimensions", SubSkillConstants.dimensionLabelMap());
        return ApiResponse.ok(res);
    }
}

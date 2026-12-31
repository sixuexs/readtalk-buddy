package com.backend.controller;

import com.backend.analytics.UserEventTypes;
import com.backend.analytics.service.UserEventService;
import com.backend.constant.SubSkillConstants;
import com.backend.document.ConversationDocument;
import com.backend.document.UserProfileDocument;
import com.backend.model.ApiResponse;
import com.backend.repository.ConversationRepository;
import com.backend.repository.UserProfileRepository;
import com.backend.user.UserContext;
import com.backend.user.UserScope;
import com.backend.user.document.UserAccountDocument;
import com.backend.user.repository.UserAccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
@Slf4j
public class UserProfileController {

    private final UserProfileRepository userProfileRepository;
    private final ConversationRepository conversationRepository;
    private final UserEventService userEventService;
    private final UserAccountRepository userAccountRepository;

    /**
     * 获取当前登录用户的档案（含名片字段）。userId 一律取自 token，不接受请求参数覆盖。
     *
     * <p>无画像文档（历史账号/未建档）时返回空画像（零值 + 账号昵称），不落库：
     * 新用户端各页面可直接渲染默认态，PUT /api/user/profile 保存时再建档。
     */
    @GetMapping("/profile")
    public ApiResponse<?> getProfile() {
        long uid = UserContext.currentUserId();
        UserProfileDocument doc = userProfileRepository.findByUserId(uid).orElse(null);
        if (doc == null) {
            doc = emptyProfile(uid);
        }
        userEventService.record(uid, UserEventTypes.PROFILE_VIEW, null);
        return ApiResponse.ok(doc);
    }

    /** 空画像视图（不保存）：id/userId 对齐建档规则，显示名取账号昵称（缺省用户名）。 */
    private UserProfileDocument emptyProfile(long uid) {
        UserProfileDocument doc = new UserProfileDocument();
        doc.setId(uid == UserContext.DEFAULT_USER_ID ? "default" : "profile-" + uid);
        doc.setUserId(uid);
        UserAccountDocument account = userAccountRepository.findById(uid).orElse(null);
        if (account != null) {
            String nickname = account.getNickname();
            doc.setDisplayName(nickname == null || nickname.isBlank() ? account.getUsername() : nickname);
        }
        return doc;
    }

    /** 更新当前用户名片字段。文档不存在时自动创建（演示用户 id="default"，其余 profile-{userId}）。 */
    @PutMapping("/profile")
    public ApiResponse<?> updateProfile(@RequestBody Map<String, Object> body) {
        long userId = UserContext.currentUserId();
        UserProfileDocument doc = userProfileRepository.findByUserId(userId)
                .orElseGet(UserProfileDocument::new);
        if (doc.getId() == null || doc.getId().isBlank()) {
            doc.setId(userId == UserContext.DEFAULT_USER_ID ? "default" : "profile-" + userId);
        }
        doc.setUserId(userId);
        if (body.get("displayName") != null) {
            doc.setDisplayName(String.valueOf(body.get("displayName")));
        }
        if (body.get("biography") != null) {
            doc.setBiography(String.valueOf(body.get("biography")));
        }
        if (body.get("status") != null) {
            doc.setStatus(String.valueOf(body.get("status")));
        }
        if (body.get("avatar") != null) {
            doc.setAvatar(String.valueOf(body.get("avatar")));
        }
        if (body.get("personality") != null) {
            doc.setPersonality(String.valueOf(body.get("personality")));
        }
        if (body.get("interests") != null) {
            doc.setInterests(toStringList(body.get("interests")));
        }
        if (body.get("labels") != null) {
            doc.setLabels(toStringList(body.get("labels")));
        }
        doc.setLastUpdated(LocalDateTime.now());
        userProfileRepository.save(doc);
        return ApiResponse.ok(doc);
    }

    /** 更新周目标打卡状态（status 与 weeklyGoals 下标对齐）。P0-3：新勾选必须附 ≥5 字复盘附言。 */
    @PutMapping("/profile/weekly-goals")
    public ApiResponse<?> updateWeeklyGoals(@RequestBody Map<String, Object> body) {
        long userId = UserContext.currentUserId();
        UserProfileDocument doc = userProfileRepository.findByUserId(userId).orElse(null);
        if (doc == null) {
            return new ApiResponse<>(404, Map.of("message", "profile not found"));
        }
        if (!(body.get("status") instanceof List<?> list)) {
            return new ApiResponse<>(400, Map.of("message", "status must be a list"));
        }
        List<Boolean> oldStatus = doc.getWeeklyGoalsStatus() == null
                ? new java.util.ArrayList<>() : doc.getWeeklyGoalsStatus();
        List<Boolean> newStatus = list.stream()
                .map(v -> Boolean.parseBoolean(String.valueOf(v)))
                .toList();

        // 本次提交的附言：submissions: [{index:int, text:string}]（非法条目静默跳过）
        java.util.Map<Integer, String> provided = new java.util.HashMap<>();
        if (body.get("submissions") instanceof List<?> subList) {
            for (Object o : subList) {
                if (o instanceof Map<?, ?> m) {
                    int idx;
                    try {
                        idx = Integer.parseInt(String.valueOf(m.get("index")));
                    } catch (NumberFormatException e) {
                        continue;
                    }
                    String text = m.get("text") == null ? "" : String.valueOf(m.get("text")).trim();
                    if (!text.isEmpty()) {
                        provided.put(idx, text);
                    }
                }
            }
        }
        // 历史附言按 index 索引
        java.util.Map<Integer, UserProfileDocument.GoalSubmission> existing = new java.util.LinkedHashMap<>();
        if (doc.getWeeklyGoalSubmissions() != null) {
            for (UserProfileDocument.GoalSubmission gs : doc.getWeeklyGoalSubmissions()) {
                existing.put(gs.getIndex(), gs);
            }
        }
        // 合并规则：新勾选必须有附言；取消勾选即移除附言；维持勾选保留历史附言（或被本次新附言覆盖）
        List<UserProfileDocument.GoalSubmission> merged = new java.util.ArrayList<>();
        for (int i = 0; i < newStatus.size(); i++) {
            boolean now = Boolean.TRUE.equals(newStatus.get(i));
            boolean was = i < oldStatus.size() && Boolean.TRUE.equals(oldStatus.get(i));
            if (!now) {
                continue;
            }
            String text = provided.get(i);
            if (text != null) {
                if (text.length() < 5) {
                    return new ApiResponse<>(400, Map.of("message", "打卡需附带一句复盘（不少于5字）"));
                }
                merged.add(new UserProfileDocument.GoalSubmission(i, text, LocalDateTime.now()));
            } else if (existing.containsKey(i)) {
                merged.add(existing.get(i));
            } else if (!was) {
                return new ApiResponse<>(400, Map.of("message", "打卡需附带一句复盘（不少于5字）"));
            }
            // was==true 且无新附言无历史附言：P0-3 上线前的旧勾选位，放行不追溯
        }
        doc.setWeeklyGoalsStatus(newStatus);
        doc.setWeeklyGoalSubmissions(merged);
        doc.setLastUpdated(LocalDateTime.now());
        userProfileRepository.save(doc);
        return ApiResponse.ok(Map.of("saved", true,
                "weeklyGoalsStatus", doc.getWeeklyGoalsStatus(),
                "weeklyGoalSubmissions", doc.getWeeklyGoalSubmissions()));
    }

    /** P1-5（勘误 #1）：按子技能查历史证据（新→旧），供诊断段下钻。subSkill 非法 → 400。 */
    @GetMapping("/evidence")
    public ApiResponse<?> getEvidence(@RequestParam String subSkill,
                                      @RequestParam(defaultValue = "20") int limit) {
        if (!SubSkillConstants.isValid(subSkill)) {
            return new ApiResponse<>(400, Map.of("message", "unknown subSkill: " + subSkill));
        }
        int cap = Math.max(1, Math.min(limit, 100));
        List<Map<String, Object>> items = new ArrayList<>();
        long uid = UserContext.currentUserId();
        for (ConversationDocument conv : conversationRepository.findAllByOrderByCreatedAtDesc()) {
            if (!UserScope.ownedBy(conv.getUserId(), uid)) {
                continue;
            }
            if (items.size() >= cap) {
                break;
            }
            ConversationDocument.Evaluation eval = conv.getEvaluation();
            if (eval == null || eval.getEvidence() == null) {
                continue;
            }
            for (ConversationDocument.EvidenceItem ei : eval.getEvidence()) {
                if (!subSkill.equals(ei.getSubSkill())) {
                    continue;
                }
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("subSkill", ei.getSubSkill());
                item.put("messageOrder", ei.getMessageOrder());
                item.put("quote", ei.getQuote());
                item.put("issue", ei.getIssue());
                item.put("rewrite", ei.getRewrite());
                item.put("polarity", ei.getPolarity());
                item.put("sessionId", conv.getId());
                item.put("theme", conv.getTheme());
                item.put("scoredAt", conv.getUpdatedAt());
                items.add(item);
                if (items.size() >= cap) {
                    break;
                }
            }
        }
        return ApiResponse.ok(Map.of("items", items));
    }

    /** 将 List<?> 安全转换为 List<String>。 */
    private List<String> toStringList(Object value) {
        if (!(value instanceof List<?> list)) {
            return new java.util.ArrayList<>();
        }
        return list.stream().map(String::valueOf).toList();
    }
}

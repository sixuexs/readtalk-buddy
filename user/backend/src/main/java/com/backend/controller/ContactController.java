package com.backend.controller;

import com.backend.entity.ContactEntity;
import com.backend.entity.VirtualCharacterEntity;
import com.backend.model.ApiException;
import com.backend.model.ApiResponse;
import com.backend.repository.ContactRepository;
import com.backend.repository.VirtualCharacterRepository;
import com.backend.util.Params;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 关系图谱：联系人列表 / 档案 / 破冰话题建议 / 虚拟人物名片
@RestController
@RequestMapping("/api/contacts")
public class ContactController {

    private static final int WARNING_DAYS = 30;

    private final ContactRepository contactRepository;
    private final VirtualCharacterRepository characterRepository;

    public ContactController(ContactRepository contactRepository, VirtualCharacterRepository characterRepository) {
        this.contactRepository = contactRepository;
        this.characterRepository = characterRepository;
    }

    /** 联系人列表 + 疏远提醒 */
    @GetMapping
    public ApiResponse<Map<String, Object>> list() {
        List<Map<String, Object>> items = new ArrayList<>();
        int warnings = 0;
        for (ContactEntity c : contactRepository.findAllByOrderByIdAsc()) {
            Map<String, Object> item = toMap(c, false);
            if (item.get("warning") != null) {
                warnings++;
            }
            items.add(item);
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("items", items);
        res.put("total", items.size());
        res.put("warningCount", warnings);
        return ApiResponse.ok(res);
    }

    /** 单个联系人档案（含破冰话题建议） */
    @GetMapping("/{id}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable String id) {
        ContactEntity c = contactRepository.findById(id)
                .orElseThrow(() -> new ApiException(404, "联系人不存在"));
        return ApiResponse.ok(toMap(c, true));
    }

    /** 更新亲密度 / 标签 / 提醒状态 */
    @PutMapping("/{id}")
    public ApiResponse<Map<String, Object>> update(@PathVariable String id,
                                                   @RequestBody(required = false) Map<String, Object> body) {
        ContactEntity c = contactRepository.findById(id)
                .orElseThrow(() -> new ApiException(404, "联系人不存在"));
        Map<String, Object> b = body == null ? new LinkedHashMap<>() : body;
        if (b.containsKey("intimacyScore")) {
            c.setIntimacyScore(Params.clamp(Params.intOf(b.get("intimacyScore"), c.getIntimacyScore()), 0, 100));
        }
        if (b.containsKey("warningDismissed")) {
            c.setWarningDismissed(Boolean.TRUE.equals(b.get("warningDismissed"))
                    || "true".equalsIgnoreCase(String.valueOf(b.get("warningDismissed"))));
        }
        if (b.containsKey("lastContactDays")) {
            c.setLastContactDays(Math.max(0, Params.intOf(b.get("lastContactDays"), c.getLastContactDays())));
        }
        if (b.containsKey("labels")) {
            c.getLabels().clear();
            c.getLabels().addAll(Params.strList(b.get("labels")));
        }
        if (b.containsKey("interests")) {
            c.getInterests().clear();
            c.getInterests().addAll(Params.strList(b.get("interests")));
        }
        contactRepository.save(c);
        return ApiResponse.ok(toMap(c, true));
    }

    /** 虚拟人物名片（破冰分析时可选为“对方”） */
    @GetMapping("/characters")
    public ApiResponse<List<Map<String, Object>>> characters() {
        List<Map<String, Object>> items = new ArrayList<>();
        for (VirtualCharacterEntity c : characterRepository.findAllByOrderByIdAsc()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", c.getId());
            item.put("name", c.getName());
            item.put("personality", c.getPersonality());
            item.put("interests", new ArrayList<>(c.getInterests()));
            item.put("labels", new ArrayList<>(c.getLabels()));
            item.put("description", c.getDescription());
            items.add(item);
        }
        return ApiResponse.ok(items);
    }

    // ──────────────────────── 内部映射 ────────────────────────

    private Map<String, Object> toMap(ContactEntity c, boolean withSuggestions) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", c.getId());
        map.put("name", c.getName());
        map.put("relationType", c.getRelationType());
        map.put("category", c.getCategory());
        map.put("intimacy", c.getIntimacyScore() == null ? 0 : c.getIntimacyScore());
        map.put("intimacyScore", c.getIntimacyScore());
        map.put("personality", c.getPersonality());
        map.put("interests", new ArrayList<>(c.getInterests()));
        map.put("labels", new ArrayList<>(c.getLabels()));
        map.put("avatar", c.getAvatarUrl());
        map.put("lastContactDays", c.getLastContactDays());
        map.put("note", c.getNote());
        map.put("warningDismissed", Boolean.TRUE.equals(c.getWarningDismissed()));
        map.put("createdAt", c.getCreatedAt());

        Map<String, Object> warning = warningOf(c);
        map.put("warning", warning);
        if (withSuggestions) {
            map.put("suggestedTopics", suggestionsOf(c));
            map.put("suggestedOpener", openerOf(c));
        }
        return map;
    }

    private Map<String, Object> warningOf(ContactEntity c) {
        int days = c.getLastContactDays() == null ? 0 : c.getLastContactDays();
        if (days < WARNING_DAYS || Boolean.TRUE.equals(c.getWarningDismissed())) {
            return null;
        }
        Map<String, Object> warning = new LinkedHashMap<>();
        warning.put("level", days >= 45 ? "high" : "medium");
        warning.put("days", days);
        warning.put("message", "已经 " + days + " 天没联系「" + c.getName() + "」了，关系会慢慢变淡。");
        return warning;
    }

    private List<String> suggestionsOf(ContactEntity c) {
        List<String> interests = new ArrayList<>(c.getInterests());
        List<String> topics = new ArrayList<>();
        String first = interests.isEmpty() ? "阅读" : interests.get(0);
        String second = interests.size() > 1 ? interests.get(1) : first;
        topics.add("从「" + first + "」切入：最近有没有在这件事上有新发现？");
        topics.add("把话题递回去：你最近在忙「" + second + "」相关的什么？");
        if (Params.notBlank(c.getNote())) {
            topics.add("用共同经历开场：" + c.getNote() + "，上次说的那件事后来怎么样了？");
        }
        topics.add("给对方留空间：先问一个容易回答的小问题，再慢慢深入。");
        return topics;
    }

    private String openerOf(ContactEntity c) {
        String first = c.getInterests() == null || c.getInterests().isEmpty()
                ? "阅读" : c.getInterests().get(0);
        return "嗨，" + c.getName() + "，最近有没有在「" + first + "」上遇到什么有意思的事？我这边刚好有点想跟你聊。";
    }
}

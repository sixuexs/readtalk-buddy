package com.backend.admin.service;

import com.backend.admin.model.AdminApiException;
import com.backend.admin.model.ContactAdminRow;
import com.backend.admin.model.PageResult;
import com.backend.document.ContactDocument;
import com.backend.repository.ContactRepository;
import com.backend.service.IntimacyService;
import com.backend.service.RelationGraphService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * 后台联系人管理服务（列表 / 详情 / 预警操作 / 亲密度重算 / 删除）。
 *
 * <p>列表为演示级内存过滤 + 内存分页：先取 {@code findAllByOrderByCreatedAtDesc()}，
 * keyword 对 name 不区分大小写 contains 过滤，warningOnly=true 时仅保留有预警联系人，
 * 预警分类复用 {@link RelationGraphService#warningFor(ContactDocument)}（与小程序图谱同口径）。
 *
 * <p>详情返回完整文档 + 亲密度四分量 + 当前预警；写操作均先校验存在性（404），
 * 再委托 {@link RelationGraphService} / {@link IntimacyService}，成功后写审计。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AdminContactService {

    /** 默认单页条数。 */
    public static final int DEFAULT_PAGE_SIZE = 20;

    /** 单页最大条数。 */
    public static final int MAX_PAGE_SIZE = 200;

    private static final String TARGET_TYPE = "contact";

    private final ContactRepository contactRepo;
    private final IntimacyService intimacyService;
    private final RelationGraphService relationGraphService;
    private final AdminAuditService auditService;

    /**
     * 分页查询联系人列表。
     *
     * @param page        页码，从 1 起（小于 1 按 1 处理）
     * @param size        单页条数（钳制 1..200）
     * @param keyword     可选，name 不区分大小写包含匹配
     * @param warningOnly 可选，true 时仅返回有预警的联系人
     */
    public PageResult<ContactAdminRow> query(int page, int size, String keyword, Boolean warningOnly) {
        List<ContactDocument> all = contactRepo.findAllByOrderByCreatedAtDesc();
        if (all == null) {
            all = List.of();
        }

        String normalizedKeyword = keyword == null ? null : keyword.trim().toLowerCase(Locale.ROOT);
        boolean onlyWarning = Boolean.TRUE.equals(warningOnly);

        List<ContactAdminRow> rows = new ArrayList<>(all.size());
        for (ContactDocument doc : all) {
            if (doc == null) {
                continue;
            }
            if (normalizedKeyword != null && !normalizedKeyword.isEmpty()) {
                String name = doc.getName();
                if (name == null || !name.toLowerCase(Locale.ROOT).contains(normalizedKeyword)) {
                    continue;
                }
            }
            Map<String, Object> warning = relationGraphService.warningFor(doc);
            if (onlyWarning && warning == null) {
                continue;
            }
            rows.add(ContactAdminRow.of(doc, warning));
        }
        return PageResult.ofInMemory(rows, page, size);
    }

    /**
     * 联系人详情：{contact: 完整文档, breakdown: 亲密度四分量, warning: 预警或 null}。
     *
     * <p>Map.of 不允许 null 值，故用 LinkedHashMap（warning 可能为 null）。
     */
    public Map<String, Object> detail(String id) {
        ContactDocument doc = requireContact(id);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("contact", doc);
        result.put("breakdown", intimacyService.breakdown(id));
        result.put("warning", relationGraphService.warningFor(doc));
        return result;
    }

    /** 暂不提醒（7 天冷却）：校验存在（404）→ RelationGraphService.dismissWarning → 审计。 */
    public Map<String, Object> dismiss(String id, String username, String ip) {
        requireContact(id);
        relationGraphService.dismissWarning(id);
        auditService.record(username, "contact_dismiss", TARGET_TYPE, id, null, ip);
        return Map.of("dismissed", true, "contactId", id);
    }

    /** 继续提醒：校验存在（404）→ RelationGraphService.resumeWarning → 审计。 */
    public Map<String, Object> resume(String id, String username, String ip) {
        requireContact(id);
        relationGraphService.resumeWarning(id);
        auditService.record(username, "contact_resume", TARGET_TYPE, id, null, ip);
        return Map.of("resumed", true, "contactId", id);
    }

    /** 重算亲密度：校验存在（404）→ calculateIntimacy → persistIntimacy → 审计实际分数。 */
    public Map<String, Object> recalculate(String id, String username, String ip) {
        ContactDocument doc = requireContact(id);
        int score = intimacyService.calculateIntimacy(doc);
        intimacyService.persistIntimacy(id, score);
        auditService.record(username, "contact_recalculate", TARGET_TYPE, id, "intimacy=" + score, ip);
        return Map.of("contactId", id, "intimacy", score);
    }

    /** 删除联系人：校验存在（404）→ RelationGraphService.deleteContact（物理删除 Mongo 文档）→ 审计。 */
    public Map<String, Object> delete(String id, String username, String ip) {
        requireContact(id);
        relationGraphService.deleteContact(id);
        auditService.record(username, "contact_delete", TARGET_TYPE, id, null, ip);
        return Map.of("deleted", true, "contactId", id);
    }

    // ──── 内部工具 ────

    /** 校验联系人存在，缺失抛 404。 */
    private ContactDocument requireContact(String id) {
        Optional<ContactDocument> found = contactRepo.findById(id);
        if (found == null || found.isEmpty()) {
            throw new AdminApiException(404, "联系人不存在");
        }
        return found.get();
    }
}

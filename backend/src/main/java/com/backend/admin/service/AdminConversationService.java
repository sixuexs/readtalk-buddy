package com.backend.admin.service;

import com.backend.admin.model.AdminApiException;
import com.backend.admin.model.ConversationAdminSummary;
import com.backend.admin.model.PageResult;
import com.backend.document.ContactDocument;
import com.backend.document.ConversationDocument;
import com.backend.repository.ContactRepository;
import com.backend.repository.ConversationRepository;
import com.backend.service.SimulationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 后台会话管理服务（列表 / 详情 / 删除 / 重新评分）。
 *
 * <p>列表用 MongoTemplate 直查（count + skip/limit，createdAt 倒序），过滤条件
 * theme/origin/scored/keyword 均可选；keyword 命 middle theme 或 personality
 * （不区分大小写 regex）。详情/删除/重评分均走 {@link ConversationRepository} 校验存在性，
 * 写操作复用 {@link SimulationService}（删除含亲密度重算、评分含画像事件），不复制其逻辑。
 *
 * <p>写操作审计由控制器传入操作人/IP；删除与重评分成功后各写一条审计。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AdminConversationService {

    /** 默认单页条数（与审计查询保持一致）。 */
    public static final int DEFAULT_PAGE_SIZE = 20;
    /** 单页最大条数。 */
    public static final int MAX_PAGE_SIZE = 200;

    private static final String ORIGIN_SIMULATION = "simulation";
    private static final String ORIGIN_OFFLINE = "offline";

    private final MongoTemplate mongoTemplate;
    private final ConversationRepository conversationRepo;
    private final ContactRepository contactRepo;
    private final SimulationService simulationService;
    private final AdminAuditService auditService;

    /**
     * 分页查询会话列表。
     *
     * @param page    页码，从 1 起（小于 1 按 1 处理）
     * @param size    单页条数（钳制 1..200）
     * @param theme   可选，主题精确匹配
     * @param origin  可选，simulation / offline；simulation 兼容 origin 为 null/不存在的旧文档
     * @param scored  可选，true→已评分，false→未评分，null→不过滤
     * @param keyword 可选，theme 或 personality 不区分大小写匹配
     */
    public PageResult<ConversationAdminSummary> query(int page, int size, String theme,
                                                      String origin, Boolean scored, String keyword) {
        int safePage = Math.max(1, page);
        int safeSize = Math.max(1, Math.min(size, MAX_PAGE_SIZE));

        Query query = buildQuery(theme, origin, scored, keyword);
        long total = mongoTemplate.count(query, ConversationDocument.class);

        query.skip((long) (safePage - 1) * safeSize)
                .limit(safeSize)
                .with(Sort.by(Sort.Direction.DESC, "createdAt"));
        List<ConversationDocument> docs = mongoTemplate.find(query, ConversationDocument.class);
        List<ConversationAdminSummary> list = toSummaries(docs == null ? List.of() : docs);
        return PageResult.of(list, total, safePage, safeSize);
    }

    /** 会话详情：ConversationDocument 全字段 + relatedContactName（扁平 JSON）。 */
    public ConversationAdminSummary.Detail detail(String id) {
        ConversationDocument doc = requireConversation(id);
        String relatedContactName = null;
        String contactId = doc.getRelatedContactId();
        if (contactId != null && !contactId.isBlank()) {
            Optional<ContactDocument> contact = contactRepo.findById(contactId);
            relatedContactName = contact == null ? null : contact.map(ContactDocument::getName).orElse(null);
        }
        return ConversationAdminSummary.Detail.of(doc, relatedContactName);
    }

    /**
     * 删除会话：先校验存在（404），再复用 SimulationService.deleteSession（内部已含关联书友亲密度重算）。
     * 成功后写审计。
     */
    public Map<String, Object> delete(String id, String username, String ip) {
        if (!conversationRepo.existsById(id)) {
            throw new AdminApiException(404, "会话不存在");
        }
        simulationService.deleteSession(id);
        auditService.record(username, "conversation_delete", "conversation", id, null, ip);
        return Map.of("deleted", true, "sessionId", id);
    }

    /**
     * 重新评分：校验存在（404）与消息非空（400），复用 SimulationService.scoreConversation。
     * LLM/解析失败统一转 502（与既有 score 接口语义一致）；成功后审计实际分数。
     */
    public Map<String, Object> rescore(String id, String username, String ip) {
        ConversationDocument doc = requireConversation(id);
        List<ConversationDocument.MessageItem> messages = doc.getMessages();
        if (messages == null || messages.isEmpty()) {
            throw new AdminApiException(400, "会话无消息，无法评分");
        }

        Map<String, Object> result;
        try {
            result = simulationService.scoreConversation(id);
        } catch (RuntimeException e) {
            throw new AdminApiException(502, "评分未成功：" + e.getMessage());
        }

        Object score = result == null ? null : result.get("score");
        auditService.record(username, "conversation_rescore", "conversation", id, "score=" + score, ip);
        return result == null ? Map.of() : result;
    }

    // ──── 查询条件组装 ────

    private Query buildQuery(String theme, String origin, Boolean scored, String keyword) {
        Query query = new Query();
        if (hasText(theme)) {
            query.addCriteria(Criteria.where("theme").is(theme.trim()));
        }

        String originFilter = normalizedFilterOrigin(origin);
        if (ORIGIN_SIMULATION.equals(originFilter)) {
            // 旧文档 origin 字段为 null 或不存在 → 按 simulation 命中
            query.addCriteria(new Criteria().orOperator(
                    Criteria.where("origin").is(ORIGIN_SIMULATION),
                    Criteria.where("origin").is(null)));
        } else if (ORIGIN_OFFLINE.equals(originFilter)) {
            query.addCriteria(Criteria.where("origin").is(ORIGIN_OFFLINE));
        }

        if (Boolean.TRUE.equals(scored)) {
            query.addCriteria(Criteria.where("score").ne(null));
        } else if (Boolean.FALSE.equals(scored)) {
            query.addCriteria(Criteria.where("score").is(null));
        }

        if (hasText(keyword)) {
            Pattern pattern = Pattern.compile(Pattern.quote(keyword.trim()), Pattern.CASE_INSENSITIVE);
            query.addCriteria(new Criteria().orOperator(
                    Criteria.where("theme").regex(pattern),
                    Criteria.where("personality").regex(pattern)));
        }
        return query;
    }

    // ──── 文档 → 列表行 ────

    private List<ConversationAdminSummary> toSummaries(List<ConversationDocument> docs) {
        Set<String> contactIds = new LinkedHashSet<>();
        for (ConversationDocument doc : docs) {
            if (doc == null) {
                continue;
            }
            String contactId = doc.getRelatedContactId();
            if (contactId != null && !contactId.isBlank()) {
                contactIds.add(contactId);
            }
        }

        Map<String, String> contactNames = new HashMap<>();
        if (!contactIds.isEmpty()) {
            Iterable<ContactDocument> contacts = contactRepo.findAllById(contactIds);
            if (contacts != null) {
                for (ContactDocument contact : contacts) {
                    if (contact != null && contact.getId() != null) {
                        contactNames.put(contact.getId(), contact.getName());
                    }
                }
            }
        }

        List<ConversationAdminSummary> summaries = new ArrayList<>(docs.size());
        for (ConversationDocument doc : docs) {
            if (doc == null) {
                continue;
            }
            summaries.add(toSummary(doc, contactNames.get(doc.getRelatedContactId())));
        }
        return summaries;
    }

    private ConversationAdminSummary toSummary(ConversationDocument doc, String relatedContactName) {
        ConversationAdminSummary summary = new ConversationAdminSummary();
        summary.setId(doc.getId());
        summary.setTheme(doc.getTheme());
        summary.setPersonality(doc.getPersonality());
        summary.setOrigin(normalizedOrigin(doc.getOrigin()));
        summary.setScore(doc.getScore());

        List<ConversationDocument.MessageItem> messages = doc.getMessages();
        summary.setMessageCount(messages == null ? 0 : messages.size());
        summary.setRelatedContactId(doc.getRelatedContactId());
        summary.setRelatedContactName(relatedContactName);
        summary.setFocusSubSkill(doc.getFocusSubSkill());
        summary.setCreatedAt(doc.getCreatedAt());
        summary.setLastActivity(lastActivity(messages));
        return summary;
    }

    /** 末条消息时间戳；无消息/消息全空项时为 0。 */
    private static long lastActivity(List<ConversationDocument.MessageItem> messages) {
        if (messages == null || messages.isEmpty()) {
            return 0L;
        }
        for (int i = messages.size() - 1; i >= 0; i--) {
            ConversationDocument.MessageItem message = messages.get(i);
            if (message != null) {
                return message.getTimestamp();
            }
        }
        return 0L;
    }

    // ──── 工具方法 ────

    private ConversationDocument requireConversation(String id) {
        Optional<ConversationDocument> found = conversationRepo.findById(id);
        if (found == null || found.isEmpty()) {
            throw new AdminApiException(404, "会话不存在");
        }
        return found.get();
    }

    /** 规范化来源：null/空白按 simulation；比较用小写。 */
    private static String normalizedOrigin(String origin) {
        if (origin == null || origin.isBlank()) {
            return ORIGIN_SIMULATION;
        }
        return origin.trim().toLowerCase(Locale.ROOT);
    }

    /** 列表过滤用来源：空白 → null（不过滤）；未知值原样返回交由调用方忽略。 */
    private static String normalizedFilterOrigin(String origin) {
        if (!hasText(origin)) {
            return null;
        }
        return origin.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}

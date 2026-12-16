package com.backend.admin.service;

import com.backend.admin.model.AdminApiException;
import com.backend.admin.model.ConversationAdminSummary;
import com.backend.admin.model.PageResult;
import com.backend.document.ContactDocument;
import com.backend.document.ConversationDocument;
import com.backend.repository.ContactRepository;
import com.backend.repository.ConversationRepository;
import com.backend.service.SimulationService;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 后台会话管理服务纯单元测试（Mockito mock MongoTemplate/仓库/SimulationService/审计，不启动 Spring）。
 */
class AdminConversationServiceTest {

    private MongoTemplate mongoTemplate;
    private ConversationRepository conversationRepo;
    private ContactRepository contactRepo;
    private SimulationService simulationService;
    private AdminAuditService auditService;
    private AdminConversationService service;

    @BeforeEach
    void setUp() {
        mongoTemplate = mock(MongoTemplate.class);
        conversationRepo = mock(ConversationRepository.class);
        contactRepo = mock(ContactRepository.class);
        simulationService = mock(SimulationService.class);
        auditService = mock(AdminAuditService.class);
        service = new AdminConversationService(mongoTemplate, conversationRepo, contactRepo,
                simulationService, auditService);
    }

    // ──── 列表 / 分页 / 过滤 ────

    @Test
    void paginationComputesSkipLimitAndDescendingSort() {
        stubPage(45, List.of());

        PageResult<ConversationAdminSummary> result = service.query(3, 20, null, null, null, null);

        Query query = capturedQuery();
        assertEquals(40L, query.getSkip());
        assertEquals(20, query.getLimit());
        assertEquals(45L, result.getTotal());
        assertEquals(3, result.getPage());
        assertEquals(20, result.getSize());

        Document sort = query.getSortObject();
        assertEquals(-1, sort.get("createdAt"));
    }

    @Test
    void pageAndSizeAreClamped() {
        stubPage(0, List.of());

        PageResult<ConversationAdminSummary> result = service.query(0, 999, null, null, null, null);

        Query query = capturedQuery();
        assertEquals(0L, query.getSkip());
        assertEquals(200, query.getLimit());
        assertEquals(1, result.getPage());
        assertEquals(200, result.getSize());
    }

    @Test
    void themeFilterIsExactMatch() {
        stubPage(0, List.of());

        service.query(1, 20, "茶歇闲聊", null, null, null);

        assertEquals("茶歇闲聊", capturedQuery().getQueryObject().get("theme"));
    }

    @Test
    void originSimulationFilterIncludesNullAndMissingOrigin() {
        stubPage(0, List.of());

        service.query(1, 20, null, "simulation", null, null);

        Document queryObject = capturedQuery().getQueryObject();
        assertFalse(queryObject.containsKey("origin"), "simulation 过滤应使用 $or 而非单键");
        List<Document> ors = queryObject.getList("$or", Document.class);
        assertNotNull(ors);
        assertEquals(2, ors.size());
        assertTrue(ors.stream().anyMatch(d -> "simulation".equals(d.get("origin"))),
                "应包含 origin=simulation 分支: " + ors);
        assertTrue(ors.stream().anyMatch(d -> d.containsKey("origin") && d.get("origin") == null),
                "应包含 origin=null 分支（兼容旧文档）: " + ors);
    }

    @Test
    void originOfflineFilterIsSingleKey() {
        stubPage(0, List.of());

        service.query(1, 20, null, "offline", null, null);

        Document queryObject = capturedQuery().getQueryObject();
        assertEquals("offline", queryObject.get("origin"));
        assertFalse(queryObject.containsKey("$or"));
    }

    @Test
    void scoredTrueFiltersScoreNotNull() {
        stubPage(0, List.of());

        service.query(1, 20, null, null, true, null);

        Document score = capturedQuery().getQueryObject().get("score", Document.class);
        assertNotNull(score, "scored=true 应产生 score 条件");
        assertTrue(score.containsKey("$ne"));
        assertNull(score.get("$ne"));
    }

    @Test
    void scoredFalseFiltersScoreIsNull() {
        stubPage(0, List.of());

        service.query(1, 20, null, null, false, null);

        Document queryObject = capturedQuery().getQueryObject();
        assertTrue(queryObject.containsKey("score"), "scored=false 应产生 score 条件");
        assertNull(queryObject.get("score"));
    }

    @Test
    void keywordFiltersThemeOrPersonalityCaseInsensitive() {
        stubPage(0, List.of());

        service.query(1, 20, null, null, null, "分享");

        List<Document> ors = capturedQuery().getQueryObject().getList("$or", Document.class);
        assertNotNull(ors);
        assertEquals(2, ors.size());
        Document themeBranch = ors.stream().filter(d -> d.containsKey("theme")).findFirst()
                .orElseThrow(() -> new AssertionError("缺少 theme 匹配分支: " + ors));
        Document personalityBranch = ors.stream().filter(d -> d.containsKey("personality")).findFirst()
                .orElseThrow(() -> new AssertionError("缺少 personality 匹配分支: " + ors));

        Pattern themePattern = regexOf(themeBranch.get("theme"));
        Pattern personalityPattern = regexOf(personalityBranch.get("personality"));
        assertNotNull(themePattern, "theme 分支应为 regex: " + themeBranch);
        assertNotNull(personalityPattern, "personality 分支应为 regex: " + personalityBranch);
        assertTrue((themePattern.flags() & Pattern.CASE_INSENSITIVE) != 0, "应不区分大小写");
        assertTrue(themePattern.pattern().contains("分享"));
        assertTrue(personalityPattern.pattern().contains("分享"));
    }

    @Test
    void blankOptionalFiltersAreIgnored() {
        stubPage(0, List.of());

        service.query(1, 20, "  ", " ", null, "");

        Document queryObject = capturedQuery().getQueryObject();
        assertTrue(queryObject.isEmpty(), "空白过滤条件不应产生查询键：" + queryObject);
    }

    @Test
    void summariesMapFieldsAndBatchResolveContactNames() {
        ConversationDocument doc = conversation("s1");
        doc.setTheme("读书交流");
        doc.setPersonality("沉稳内敛观察者");
        doc.setOrigin("offline");
        doc.setScore(80);
        doc.setRelatedContactId("c1");
        doc.setFocusSubSkill("active_questioning");
        doc.setMessages(List.of(
                new ConversationDocument.MessageItem(1, "self", "", "你好", 1000L),
                new ConversationDocument.MessageItem(2, "other", "", "你好呀", 2000L)));
        stubPage(1, List.of(doc));

        ContactDocument contact = new ContactDocument();
        contact.setId("c1");
        contact.setName("张三");
        when(contactRepo.findAllById(any())).thenReturn(List.of(contact));

        PageResult<ConversationAdminSummary> result = service.query(1, 20, null, null, null, null);

        assertEquals(1, result.getList().size());
        ConversationAdminSummary summary = result.getList().get(0);
        assertAll(
                () -> assertEquals("s1", summary.getId()),
                () -> assertEquals("读书交流", summary.getTheme()),
                () -> assertEquals("沉稳内敛观察者", summary.getPersonality()),
                () -> assertEquals("offline", summary.getOrigin()),
                () -> assertEquals(80, summary.getScore().intValue()),
                () -> assertEquals(2, summary.getMessageCount()),
                () -> assertEquals("c1", summary.getRelatedContactId()),
                () -> assertEquals("张三", summary.getRelatedContactName()),
                () -> assertEquals("active_questioning", summary.getFocusSubSkill()),
                () -> assertEquals(2000L, summary.getLastActivity()));
    }

    @Test
    void summaryHandlesNullOriginAndNullMessages() {
        ConversationDocument doc = conversation("s1");
        doc.setOrigin(null);
        doc.setMessages(null);
        stubPage(1, List.of(doc));

        ConversationAdminSummary summary = service.query(1, 20, null, null, null, null)
                .getList().get(0);

        assertAll(
                () -> assertEquals("simulation", summary.getOrigin(), "origin 为 null 时规范化为 simulation"),
                () -> assertEquals(0, summary.getMessageCount()),
                () -> assertEquals(0L, summary.getLastActivity()),
                () -> assertNull(summary.getRelatedContactName()));
        verifyNoInteractions(contactRepo);
    }

    // ──── 详情 ────

    @Test
    void detailReturnsConversationFieldsPlusContactName() {
        ConversationDocument doc = conversation("s1");
        doc.setTheme("茶歇闲聊");
        doc.setSystemPrompt("system prompt");
        doc.setScore(77);
        doc.setOrigin("simulation");
        doc.setRelatedContactId("c1");
        doc.setSelfState("紧张");
        doc.setSelfComment("还需练习");
        doc.setMessages(List.of(new ConversationDocument.MessageItem(1, "self", "", "hi", 1000L)));
        doc.setCreatedAt(LocalDateTime.of(2026, 11, 1, 10, 0));
        when(conversationRepo.findById("s1")).thenReturn(Optional.of(doc));

        ContactDocument contact = new ContactDocument();
        contact.setId("c1");
        contact.setName("李四");
        when(contactRepo.findById("c1")).thenReturn(Optional.of(contact));

        ConversationAdminSummary.Detail detail = service.detail("s1");

        assertAll(
                () -> assertEquals("s1", detail.getId()),
                () -> assertEquals("茶歇闲聊", detail.getTheme()),
                () -> assertEquals("system prompt", detail.getSystemPrompt()),
                () -> assertEquals(77, detail.getScore().intValue()),
                () -> assertEquals("simulation", detail.getOrigin()),
                () -> assertEquals("c1", detail.getRelatedContactId()),
                () -> assertEquals("紧张", detail.getSelfState()),
                () -> assertEquals("还需练习", detail.getSelfComment()),
                () -> assertEquals(1, detail.getMessages().size()),
                () -> assertEquals(LocalDateTime.of(2026, 11, 1, 10, 0), detail.getCreatedAt()),
                () -> assertEquals("李四", detail.getRelatedContactName()));
    }

    @Test
    void detailMissingThrows404() {
        when(conversationRepo.findById("ghost")).thenReturn(Optional.empty());

        AdminApiException e = assertThrows(AdminApiException.class, () -> service.detail("ghost"));

        assertEquals(404, e.getCode());
        assertEquals("会话不存在", e.getMessage());
        verifyNoInteractions(contactRepo);
    }

    // ──── 删除 ────

    @Test
    void deleteMissingThrows404() {
        when(conversationRepo.existsById("ghost")).thenReturn(false);

        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.delete("ghost", "admin", "1.2.3.4"));

        assertEquals(404, e.getCode());
        assertEquals("会话不存在", e.getMessage());
        verify(simulationService, never()).deleteSession(anyString());
        verify(auditService, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void deleteSuccessCallsSimulationServiceAndWritesAudit() {
        when(conversationRepo.existsById("s1")).thenReturn(true);
        when(simulationService.deleteSession("s1"))
                .thenReturn(Map.<String, Object>of("deleted", true, "sessionId", "s1"));

        Map<String, Object> result = service.delete("s1", "admin", "1.2.3.4");

        assertEquals(true, result.get("deleted"));
        assertEquals("s1", result.get("sessionId"));
        verify(simulationService).deleteSession("s1");
        verify(auditService).record("admin", "conversation_delete", "conversation", "s1", null, "1.2.3.4");
    }

    // ──── 重新评分 ────

    @Test
    void rescoreMissingConversationThrows404() {
        when(conversationRepo.findById("ghost")).thenReturn(Optional.empty());

        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.rescore("ghost", "admin", "1.2.3.4"));

        assertEquals(404, e.getCode());
        verify(simulationService, never()).scoreConversation(anyString());
    }

    @Test
    void rescoreEmptyMessagesThrows400() {
        ConversationDocument doc = conversation("s1");
        doc.setMessages(List.of());
        when(conversationRepo.findById("s1")).thenReturn(Optional.of(doc));

        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.rescore("s1", "admin", "1.2.3.4"));

        assertEquals(400, e.getCode());
        assertEquals("会话无消息，无法评分", e.getMessage());
        verify(simulationService, never()).scoreConversation(anyString());
        verify(auditService, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void rescoreFailureFromSimulationThrows502() {
        when(conversationRepo.findById("s1")).thenReturn(Optional.of(scoredConversationWithMessages("s1")));
        when(simulationService.scoreConversation("s1")).thenThrow(new RuntimeException("LLM 超时"));

        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.rescore("s1", "admin", "1.2.3.4"));

        assertEquals(502, e.getCode());
        assertEquals("评分未成功：LLM 超时", e.getMessage());
        verify(auditService, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    void rescoreSuccessReturnsResultAndWritesAudit() {
        when(conversationRepo.findById("s1")).thenReturn(Optional.of(scoredConversationWithMessages("s1")));
        when(simulationService.scoreConversation("s1"))
                .thenReturn(Map.<String, Object>of("score", 85));

        Map<String, Object> result = service.rescore("s1", "admin", "1.2.3.4");

        assertEquals(85, result.get("score"));
        verify(simulationService).scoreConversation("s1");
        verify(auditService).record("admin", "conversation_rescore", "conversation", "s1", "score=85", "1.2.3.4");
    }

    // ──── 夹具 / 工具 ────

    private void stubPage(long total, List<ConversationDocument> docs) {
        when(mongoTemplate.count(any(Query.class), eq(ConversationDocument.class))).thenReturn(total);
        when(mongoTemplate.find(any(Query.class), eq(ConversationDocument.class))).thenReturn(docs);
    }

    /** 捕获传给 find 的 Query（count 与 find 传的是同一个实例，捕获一次即可）。 */
    private Query capturedQuery() {
        ArgumentCaptor<Query> captor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(captor.capture(), eq(ConversationDocument.class));
        return captor.getValue();
    }

    private static ConversationDocument conversation(String id) {
        ConversationDocument doc = new ConversationDocument();
        doc.setId(id);
        doc.setTheme("主题-" + id);
        doc.setPersonality("性格-" + id);
        return doc;
    }

    private static ConversationDocument scoredConversationWithMessages(String id) {
        ConversationDocument doc = conversation(id);
        doc.setScore(70);
        doc.setMessages(List.of(
                new ConversationDocument.MessageItem(1, "self", "", "你好", 1000L),
                new ConversationDocument.MessageItem(2, "other", "", "你好呀", 2000L)));
        return doc;
    }

    /** 从 regex 条件值中还原 Pattern（兼容 Pattern 直接值与 {$regex: Pattern} 两种编码）。 */
    private static Pattern regexOf(Object value) {
        if (value instanceof Pattern pattern) {
            return pattern;
        }
        if (value instanceof Document document) {
            Object inner = document.get("$regex");
            if (inner instanceof Pattern pattern) {
                return pattern;
            }
        }
        return null;
    }
}

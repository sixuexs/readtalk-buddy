package com.backend.admin.service;

import com.backend.admin.model.AdminApiException;
import com.backend.admin.model.ContactAdminRow;
import com.backend.admin.model.PageResult;
import com.backend.document.ContactDocument;
import com.backend.repository.ContactRepository;
import com.backend.service.IntimacyService;
import com.backend.service.RelationGraphService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 后台联系人管理服务纯单元测试（Mockito mock 仓库/IntimacyService/RelationGraphService/审计，不启动 Spring）。
 */
class AdminContactServiceTest {

    private ContactRepository contactRepo;
    private IntimacyService intimacyService;
    private RelationGraphService relationGraphService;
    private AdminAuditService auditService;
    private AdminContactService service;

    @BeforeEach
    void setUp() {
        contactRepo = mock(ContactRepository.class);
        intimacyService = mock(IntimacyService.class);
        relationGraphService = mock(RelationGraphService.class);
        auditService = mock(AdminAuditService.class);
        service = new AdminContactService(contactRepo, intimacyService, relationGraphService, auditService);
    }

    // ──── 列表 / 过滤 / 分页 ────

    @Test
    void keywordFiltersByNameCaseInsensitiveAndTrimming() {
        ContactDocument zhang = contact("c1", "张三");
        ContactDocument upper = contact("c2", "Alice");
        ContactDocument lower = contact("c3", "alice");
        ContactDocument noName = contact("c4", null);
        when(contactRepo.findAllByOrderByCreatedAtDesc())
                .thenReturn(List.of(zhang, upper, lower, noName));
        when(relationGraphService.warningFor(any(ContactDocument.class))).thenReturn(null);

        PageResult<ContactAdminRow> result = service.query(1, 20, " ALICE ", null);

        assertEquals(2, result.getTotal());
        assertEquals(List.of("c2", "c3"), ids(result));
        assertEquals("Alice", result.getList().get(0).getName());
        assertNull(result.getList().get(0).getWarning());
    }

    @Test
    void keywordMatchesChineseName() {
        when(contactRepo.findAllByOrderByCreatedAtDesc())
                .thenReturn(List.of(contact("c1", "张三"), contact("c2", "李四")));
        when(relationGraphService.warningFor(any(ContactDocument.class))).thenReturn(null);

        PageResult<ContactAdminRow> result = service.query(1, 20, "张", null);

        assertEquals(1, result.getTotal());
        assertEquals(List.of("c1"), ids(result));
    }

    @Test
    void warningOnlyKeepsContactsWithWarningAndFillsRowWarning() {
        ContactDocument warningContact = contact("c1", "张三");
        ContactDocument normalContact = contact("c2", "李四");
        when(contactRepo.findAllByOrderByCreatedAtDesc())
                .thenReturn(List.of(warningContact, normalContact));

        Map<String, Object> warning = Map.of(
                "contactId", "c1", "type", "DECAY", "level", "RED",
                "reason", "关系正在降温", "dismissed", false);
        when(relationGraphService.warningFor(any(ContactDocument.class))).thenAnswer(invocation -> {
            ContactDocument doc = invocation.getArgument(0);
            return "c1".equals(doc.getId()) ? warning : null;
        });

        PageResult<ContactAdminRow> onlyWarning = service.query(1, 20, null, true);

        assertEquals(1, onlyWarning.getTotal());
        assertEquals(List.of("c1"), ids(onlyWarning));
        assertSame(warning, onlyWarning.getList().get(0).getWarning());

        PageResult<ContactAdminRow> all = service.query(1, 20, null, false);

        assertEquals(2, all.getTotal());
        assertSame(warning, all.getList().get(0).getWarning());
        assertNull(all.getList().get(1).getWarning());
    }

    @Test
    void listMapsContactFieldsToRow() {
        ContactDocument doc = contact("c1", "张三");
        doc.setRelationType("朋友");
        doc.setAvatar("张");
        doc.setIntimacy(66);
        doc.setLastContactDays(12);
        doc.setCreatedAt(LocalDateTime.of(2026, 11, 1, 10, 0));
        doc.setUpdatedAt(LocalDateTime.of(2026, 11, 2, 10, 0));
        when(contactRepo.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(doc));
        when(relationGraphService.warningFor(doc)).thenReturn(null);

        ContactAdminRow row = service.query(1, 20, null, null).getList().get(0);

        assertAll(
                () -> assertEquals("c1", row.getId()),
                () -> assertEquals("张三", row.getName()),
                () -> assertEquals("朋友", row.getRelationType()),
                () -> assertEquals("张", row.getAvatar()),
                () -> assertEquals(66, row.getIntimacy()),
                () -> assertEquals(12, row.getLastContactDays()),
                () -> assertEquals(LocalDateTime.of(2026, 11, 1, 10, 0), row.getCreatedAt()),
                () -> assertEquals(LocalDateTime.of(2026, 11, 2, 10, 0), row.getUpdatedAt()));
    }

    @Test
    void inMemoryPaginationPreservesOrderAndTotal() {
        when(contactRepo.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(
                contact("c1", "一"), contact("c2", "二"), contact("c3", "三"),
                contact("c4", "四"), contact("c5", "五")));
        when(relationGraphService.warningFor(any(ContactDocument.class))).thenReturn(null);

        PageResult<ContactAdminRow> page2 = service.query(2, 2, null, null);

        assertAll(
                () -> assertEquals(5, page2.getTotal()),
                () -> assertEquals(2, page2.getPage()),
                () -> assertEquals(2, page2.getSize()),
                () -> assertEquals(List.of("c3", "c4"), ids(page2)));
    }

    @Test
    void pageAndSizeAreClamped() {
        when(contactRepo.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(contact("c1", "一")));
        when(relationGraphService.warningFor(any(ContactDocument.class))).thenReturn(null);

        PageResult<ContactAdminRow> result = service.query(0, 999, null, null);

        assertAll(
                () -> assertEquals(1, result.getPage()),
                () -> assertEquals(200, result.getSize()),
                () -> assertEquals(1, result.getList().size()));
    }

    // ──── 详情 ────

    @Test
    void detailIncludesContactBreakdownAndWarning() {
        ContactDocument doc = contact("c1", "张三");
        when(contactRepo.findById("c1")).thenReturn(Optional.of(doc));

        IntimacyService.IntimacyBreakdown breakdown = new IntimacyService.IntimacyBreakdown(
                0.8, 0.5, 0.4, 0.9,
                0.25, 0.25, 0.25, 0.25,
                20.0, 12.5, 10.0, 22.5, 65);
        when(intimacyService.breakdown("c1")).thenReturn(breakdown);

        Map<String, Object> warning = Map.of("contactId", "c1", "type", "STAGNATION");
        when(relationGraphService.warningFor(doc)).thenReturn(warning);

        Map<String, Object> detail = service.detail("c1");

        assertEquals(3, detail.size());
        assertSame(doc, detail.get("contact"));
        assertSame(breakdown, detail.get("breakdown"));
        assertSame(warning, detail.get("warning"));
        assertEquals(65, ((IntimacyService.IntimacyBreakdown) detail.get("breakdown")).score());
    }

    @Test
    void detailWithoutWarningStillContainsWarningKey() {
        ContactDocument doc = contact("c1", "张三");
        when(contactRepo.findById("c1")).thenReturn(Optional.of(doc));
        when(intimacyService.breakdown("c1")).thenReturn(null);
        when(relationGraphService.warningFor(doc)).thenReturn(null);

        Map<String, Object> detail = service.detail("c1");

        assertTrue(detail.containsKey("warning"), "LinkedHashMap 需保留 null 的 warning 键");
        assertNull(detail.get("warning"));
    }

    @Test
    void detailMissingThrows404() {
        when(contactRepo.findById("ghost")).thenReturn(Optional.empty());

        AdminApiException e = assertThrows(AdminApiException.class, () -> service.detail("ghost"));

        assertEquals(404, e.getCode());
        assertEquals("联系人不存在", e.getMessage());
        verifyNoInteractions(intimacyService, relationGraphService);
    }

    // ──── 写操作成功路径 ────

    @Test
    void dismissSuccessDelegatesAndAudits() {
        when(contactRepo.findById("c1")).thenReturn(Optional.of(contact("c1", "张三")));

        Map<String, Object> result = service.dismiss("c1", "admin", "1.2.3.4");

        assertAll(
                () -> assertEquals(true, result.get("dismissed")),
                () -> assertEquals("c1", result.get("contactId")));
        verify(relationGraphService).dismissWarning("c1");
        verify(auditService).record("admin", "contact_dismiss", "contact", "c1", null, "1.2.3.4");
    }

    @Test
    void resumeSuccessDelegatesAndAudits() {
        when(contactRepo.findById("c1")).thenReturn(Optional.of(contact("c1", "张三")));

        Map<String, Object> result = service.resume("c1", "admin", "1.2.3.4");

        assertAll(
                () -> assertEquals(true, result.get("resumed")),
                () -> assertEquals("c1", result.get("contactId")));
        verify(relationGraphService).resumeWarning("c1");
        verify(auditService).record("admin", "contact_resume", "contact", "c1", null, "1.2.3.4");
    }

    @Test
    void recalculateCalculatesPersistsAndAuditsScore() {
        ContactDocument doc = contact("c1", "张三");
        when(contactRepo.findById("c1")).thenReturn(Optional.of(doc));
        when(intimacyService.calculateIntimacy(doc)).thenReturn(88);

        Map<String, Object> result = service.recalculate("c1", "admin", "1.2.3.4");

        assertAll(
                () -> assertEquals("c1", result.get("contactId")),
                () -> assertEquals(88, result.get("intimacy")));
        verify(intimacyService).calculateIntimacy(doc);
        verify(intimacyService).persistIntimacy("c1", 88);
        verify(auditService).record("admin", "contact_recalculate", "contact", "c1", "intimacy=88", "1.2.3.4");
    }

    @Test
    void deleteSuccessDelegatesAndAudits() {
        when(contactRepo.findById("c1")).thenReturn(Optional.of(contact("c1", "张三")));

        Map<String, Object> result = service.delete("c1", "admin", "1.2.3.4");

        assertAll(
                () -> assertEquals(true, result.get("deleted")),
                () -> assertEquals("c1", result.get("contactId")));
        verify(relationGraphService).deleteContact("c1");
        verify(auditService).record("admin", "contact_delete", "contact", "c1", null, "1.2.3.4");
    }

    // ──── 写操作不存在 404 ────

    @Test
    void writeOperationsMissingContactThrow404WithoutSideEffects() {
        when(contactRepo.findById("ghost")).thenReturn(Optional.empty());

        assertAll(
                () -> assertEquals(404, assertThrows(AdminApiException.class,
                        () -> service.dismiss("ghost", "admin", "1.2.3.4")).getCode()),
                () -> assertEquals(404, assertThrows(AdminApiException.class,
                        () -> service.resume("ghost", "admin", "1.2.3.4")).getCode()),
                () -> assertEquals(404, assertThrows(AdminApiException.class,
                        () -> service.recalculate("ghost", "admin", "1.2.3.4")).getCode()),
                () -> assertEquals(404, assertThrows(AdminApiException.class,
                        () -> service.delete("ghost", "admin", "1.2.3.4")).getCode()));

        verifyNoInteractions(relationGraphService, intimacyService);
        verify(auditService, never()).record(any(), any(), any(), any(), any(), any());
    }

    // ──── 夹具 / 工具 ────

    private static ContactDocument contact(String id, String name) {
        ContactDocument doc = new ContactDocument();
        doc.setId(id);
        doc.setName(name);
        doc.setCreatedAt(LocalDateTime.of(2026, 11, 1, 10, 0));
        return doc;
    }

    private static List<String> ids(PageResult<ContactAdminRow> result) {
        return result.getList().stream().map(ContactAdminRow::getId).toList();
    }
}

package com.backend.admin.service;

import com.backend.admin.document.AdminAuditLogDocument;
import com.backend.admin.model.AdminApiException;
import com.backend.admin.model.PageResult;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * 审计日志查询服务纯单元测试（Mockito mock MongoTemplate，不启动 Spring）。
 */
class AdminAuditQueryServiceTest {

    private MongoTemplate mongoTemplate;
    private AdminAuditQueryService service;

    @BeforeEach
    void setUp() {
        mongoTemplate = mock(MongoTemplate.class);
        service = new AdminAuditQueryService(mongoTemplate);
    }

    private void stubCount(long total) {
        when(mongoTemplate.count(any(Query.class), eq(AdminAuditLogDocument.class))).thenReturn(total);
    }

    private void stubFind(List<AdminAuditLogDocument> list) {
        when(mongoTemplate.find(any(Query.class), eq(AdminAuditLogDocument.class))).thenReturn(list);
    }

    /** 捕获传给 find 的 Query（count 与 find 传的是同一个实例，捕获一次即可）。 */
    private Query capturedQuery() {
        ArgumentCaptor<Query> captor = ArgumentCaptor.forClass(Query.class);
        verify(mongoTemplate).find(captor.capture(), eq(AdminAuditLogDocument.class));
        return captor.getValue();
    }

    @Test
    void paginationComputesSkipAndLimit() {
        stubCount(45);
        stubFind(List.of());

        PageResult<AdminAuditLogDocument> result = service.query(3, 20, null, null, null, null);

        Query query = capturedQuery();
        assertEquals(40L, query.getSkip());
        assertEquals(20, query.getLimit());
        assertEquals(45L, result.getTotal());
        assertEquals(3, result.getPage());
        assertEquals(20, result.getSize());

        // 按 createdAt 倒序
        Document sort = query.getSortObject();
        assertEquals(-1, sort.get("createdAt"));
    }

    @Test
    void pageBelowOneFallsBackToFirstPage() {
        stubCount(0);
        stubFind(List.of());

        service.query(0, 20, null, null, null, null);

        Query query = capturedQuery();
        assertEquals(0L, query.getSkip());
        assertEquals(20, query.getLimit());
    }

    @Test
    void usernameAndActionAreExactFilters() {
        stubCount(1);
        stubFind(List.of());

        service.query(1, 20, "admin", "login", null, null);

        Document queryObject = capturedQuery().getQueryObject();
        assertEquals("admin", queryObject.get("username"));
        assertEquals("login", queryObject.get("action"));
    }

    @Test
    void createdAtRangeFiltersApplied() {
        stubCount(0);
        stubFind(List.of());

        service.query(1, 20, null, null, "2026-11-27T00:00:00", "2026-11-28T00:00:00");

        Document createdAt = capturedQuery().getQueryObject().get("createdAt", Document.class);
        assertNotNull(createdAt, "createdAt 范围条件应存在");
        assertNotNull(createdAt.get("$gte"));
        assertNotNull(createdAt.get("$lte"));
    }

    @Test
    void blankOptionalFiltersAreIgnored() {
        stubCount(0);
        stubFind(List.of());

        service.query(1, 20, "  ", "", "  ", null);

        Document queryObject = capturedQuery().getQueryObject();
        assertTrue(queryObject.isEmpty(), "空白过滤条件不应产生查询键：" + queryObject);
    }

    @Test
    void invalidFromThrowsAdminApiException400() {
        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.query(1, 20, null, null, "2026/11/27 00:00:00", null));

        assertEquals(400, e.getCode());
        assertEquals("时间格式不正确", e.getMessage());
        verify(mongoTemplate, never()).count(any(Query.class), eq(AdminAuditLogDocument.class));
        verify(mongoTemplate, never()).find(any(Query.class), eq(AdminAuditLogDocument.class));
    }

    @Test
    void invalidToThrowsAdminApiException400() {
        AdminApiException e = assertThrows(AdminApiException.class,
                () -> service.query(1, 20, null, null, null, "not-a-time"));

        assertEquals(400, e.getCode());
        verifyNoInteractions(mongoTemplate);
    }

    @Test
    void emptyResultReturnsZeroTotalAndEmptyList() {
        stubCount(0);
        stubFind(List.of());

        PageResult<AdminAuditLogDocument> result = service.query(1, 20, "ghost", null, null, null);

        assertEquals(0L, result.getTotal());
        assertNotNull(result.getList());
        assertTrue(result.getList().isEmpty());
    }

    @Test
    void sizeAboveMaxIsClampedTo200() {
        stubCount(0);
        stubFind(List.of());

        PageResult<AdminAuditLogDocument> result = service.query(1, 999, null, null, null, null);

        assertEquals(200, capturedQuery().getLimit());
        assertEquals(200, result.getSize());
    }

    @Test
    void sizeBelowOneIsClampedToOne() {
        stubCount(0);
        stubFind(List.of());

        PageResult<AdminAuditLogDocument> result = service.query(1, 0, null, null, null, null);

        assertEquals(1, capturedQuery().getLimit());
        assertEquals(1, result.getSize());
    }
}

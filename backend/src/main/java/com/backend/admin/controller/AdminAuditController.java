package com.backend.admin.controller;

import com.backend.admin.document.AdminAuditLogDocument;
import com.backend.admin.model.PageResult;
import com.backend.admin.service.AdminAuditQueryService;
import com.backend.model.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 审计日志查询端点。鉴权由 AdminAuthInterceptor 统一处理（/api/admin/** 全拦截），
 * 控制器只负责参数透传与默认值，不包含任何鉴权逻辑。
 */
@RestController
@RequestMapping("/api/admin/audit-logs")
@RequiredArgsConstructor
public class AdminAuditController {

    private final AdminAuditQueryService auditQueryService;

    /**
     * GET /api/admin/audit-logs?page=1&amp;size=20&amp;username=&amp;action=&amp;from=&amp;to=
     *
     * <p>返回 ApiResponse.ok(PageResult&lt;AdminAuditLogDocument&gt;)，按 createdAt 倒序。
     */
    @GetMapping
    public ApiResponse<PageResult<AdminAuditLogDocument>> list(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {
        int safePage = page == null ? 1 : page;
        int safeSize = size == null ? AdminAuditQueryService.DEFAULT_PAGE_SIZE : size;
        return ApiResponse.ok(auditQueryService.query(safePage, safeSize, username, action, from, to));
    }
}

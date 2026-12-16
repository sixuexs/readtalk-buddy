package com.backend.admin.controller;

import com.backend.admin.model.ContactAdminRow;
import com.backend.admin.model.PageResult;
import com.backend.admin.security.AdminAuthInterceptor;
import com.backend.admin.service.AdminContactService;
import com.backend.model.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 后台联系人管理端点。鉴权由 AdminAuthInterceptor 统一处理（/api/admin/** 全拦截）；
 * 写操作从 request 取操作人/IP 传给服务层写审计，控制器自身不做鉴权。
 */
@RestController
@RequestMapping("/api/admin/contacts")
@RequiredArgsConstructor
public class AdminContactController {

    private final AdminContactService contactService;

    /**
     * GET /api/admin/contacts?page=1&amp;size=20&amp;keyword=&amp;warningOnly=false
     *
     * <p>全量取数后内存过滤（name 不区分大小写 contains / 仅预警）+ 内存分页。
     */
    @GetMapping
    public ApiResponse<PageResult<ContactAdminRow>> list(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Boolean warningOnly) {
        int safePage = page == null ? 1 : page;
        int safeSize = size == null ? AdminContactService.DEFAULT_PAGE_SIZE : size;
        return ApiResponse.ok(contactService.query(safePage, safeSize, keyword, warningOnly));
    }

    /**
     * GET /api/admin/contacts/{id} → {contact: 完整文档, breakdown: 四分量, warning: 预警或 null}。
     * 不存在 404。
     */
    @GetMapping("/{id}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable String id) {
        return ApiResponse.ok(contactService.detail(id));
    }

    /** POST /api/admin/contacts/{id}/dismiss → {dismissed:true, contactId}；不存在 404。 */
    @PostMapping("/{id}/dismiss")
    public ApiResponse<Map<String, Object>> dismiss(@PathVariable String id, HttpServletRequest request) {
        return ApiResponse.ok(contactService.dismiss(id,
                AdminAuthInterceptor.usernameOf(request), AdminAuthController.clientIp(request)));
    }

    /** POST /api/admin/contacts/{id}/resume → {resumed:true, contactId}；不存在 404。 */
    @PostMapping("/{id}/resume")
    public ApiResponse<Map<String, Object>> resume(@PathVariable String id, HttpServletRequest request) {
        return ApiResponse.ok(contactService.resume(id,
                AdminAuthInterceptor.usernameOf(request), AdminAuthController.clientIp(request)));
    }

    /** POST /api/admin/contacts/{id}/recalculate → {contactId, intimacy}；不存在 404。 */
    @PostMapping("/{id}/recalculate")
    public ApiResponse<Map<String, Object>> recalculate(@PathVariable String id, HttpServletRequest request) {
        return ApiResponse.ok(contactService.recalculate(id,
                AdminAuthInterceptor.usernameOf(request), AdminAuthController.clientIp(request)));
    }

    /** DELETE /api/admin/contacts/{id} → {deleted:true, contactId}；不存在 404。 */
    @DeleteMapping("/{id}")
    public ApiResponse<Map<String, Object>> delete(@PathVariable String id, HttpServletRequest request) {
        return ApiResponse.ok(contactService.delete(id,
                AdminAuthInterceptor.usernameOf(request), AdminAuthController.clientIp(request)));
    }
}

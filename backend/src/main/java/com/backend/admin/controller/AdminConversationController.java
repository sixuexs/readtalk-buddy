package com.backend.admin.controller;

import com.backend.admin.model.ConversationAdminSummary;
import com.backend.admin.model.PageResult;
import com.backend.admin.security.AdminAuthInterceptor;
import com.backend.admin.service.AdminConversationService;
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
 * 后台会话管理端点。鉴权由 AdminAuthInterceptor 统一处理（/api/admin/** 全拦截）；
 * 写操作从 request 取操作人/IP 传给服务层写审计，控制器自身不做鉴权。
 */
@RestController
@RequestMapping("/api/admin/conversations")
@RequiredArgsConstructor
public class AdminConversationController {

    private final AdminConversationService conversationService;

    /**
     * GET /api/admin/conversations?page=1&amp;size=20&amp;theme=&amp;origin=&amp;scored=&amp;keyword=
     *
     * <p>返回 ApiResponse.ok(PageResult&lt;ConversationAdminSummary&gt;)，createdAt 倒序。
     */
    @GetMapping
    public ApiResponse<PageResult<ConversationAdminSummary>> list(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size,
            @RequestParam(required = false) String theme,
            @RequestParam(required = false) String origin,
            @RequestParam(required = false) Boolean scored,
            @RequestParam(required = false) String keyword) {
        int safePage = page == null ? 1 : page;
        int safeSize = size == null ? AdminConversationService.DEFAULT_PAGE_SIZE : size;
        return ApiResponse.ok(conversationService.query(safePage, safeSize, theme, origin, scored, keyword));
    }

    /** GET /api/admin/conversations/{id} → 详情（ConversationDocument 全字段 + relatedContactName）。 */
    @GetMapping("/{id}")
    public ApiResponse<ConversationAdminSummary.Detail> detail(@PathVariable String id) {
        return ApiResponse.ok(conversationService.detail(id));
    }

    /** DELETE /api/admin/conversations/{id} → {deleted:true, sessionId}；不存在 404。 */
    @DeleteMapping("/{id}")
    public ApiResponse<Map<String, Object>> delete(@PathVariable String id, HttpServletRequest request) {
        return ApiResponse.ok(conversationService.delete(id,
                AdminAuthInterceptor.usernameOf(request), AdminAuthController.clientIp(request)));
    }

    /** POST /api/admin/conversations/{id}/rescore → 评分结果 Map；无消息 400 / LLM 失败 502。 */
    @PostMapping("/{id}/rescore")
    public ApiResponse<Map<String, Object>> rescore(@PathVariable String id, HttpServletRequest request) {
        return ApiResponse.ok(conversationService.rescore(id,
                AdminAuthInterceptor.usernameOf(request), AdminAuthController.clientIp(request)));
    }
}

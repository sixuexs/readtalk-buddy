package com.backend.notification.controller;

import com.backend.model.ApiResponse;
import com.backend.notification.service.NotificationService;
import com.backend.user.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 站内消息端点（用户端）。鉴权由 UserAuthInterceptor 统一处理（/api/** 全拦截）。
 *
 * <p>userId 一律取自登录 token（UserContext），不接受请求参数指定其他用户。
 */
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    /** GET /api/notifications?limit=30 — 我的消息列表（新→旧）+ 未读数。 */
    @GetMapping
    public ApiResponse<?> list(@RequestParam(defaultValue = "30") int limit) {
        long userId = UserContext.currentUserId();
        return ApiResponse.ok(notificationService.list(userId, limit));
    }

    /** GET /api/notifications/unread-count — 未读数（首页/个人中心角标）。 */
    @GetMapping("/unread-count")
    public ApiResponse<?> unreadCount() {
        long userId = UserContext.currentUserId();
        return ApiResponse.ok(Map.of("unread", notificationService.unreadCount(userId)));
    }

    /** POST /api/notifications/{id}/read — 标记单条已读（仅本人消息）。 */
    @PostMapping("/{id}/read")
    public ApiResponse<?> markRead(@PathVariable String id) {
        long userId = UserContext.currentUserId();
        if (!notificationService.markRead(userId, id)) {
            return new ApiResponse<>(404, Map.of("message", "notification not found"));
        }
        return ApiResponse.ok(Map.of("read", true, "unread", notificationService.unreadCount(userId)));
    }

    /** POST /api/notifications/read-all — 全部已读。 */
    @PostMapping("/read-all")
    public ApiResponse<?> markAllRead() {
        long userId = UserContext.currentUserId();
        long updated = notificationService.markAllRead(userId);
        return ApiResponse.ok(Map.of("updated", updated, "unread", notificationService.unreadCount(userId)));
    }
}

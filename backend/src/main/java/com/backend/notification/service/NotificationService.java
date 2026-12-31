package com.backend.notification.service;

import com.backend.notification.document.NotificationDocument;
import com.backend.notification.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 站内消息服务：系统反馈（周报 / 连续训练 / 徽章）的幂等写入、列表与已读管理。
 *
 * <p>写入约定：{@code id} 由调用方按业务键生成（如 {@code weekly:6:2026-W51}），
 * 同 id 重复写入直接跳过；任何写入异常只记日志、绝不阻断业务主流程。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    static final int MAX_LIMIT = 50;

    private final NotificationRepository repo;

    /**
     * 幂等写入一条站内消息。
     *
     * @return true=本次新建；false=已存在或写入失败
     */
    public boolean notifyOnce(String id, Long userId, String type, String title, String content, String link) {
        try {
            if (id == null || id.isBlank() || userId == null || type == null || title == null) {
                return false;
            }
            if (repo.existsById(id)) {
                return false;
            }
            NotificationDocument doc = new NotificationDocument();
            doc.setId(id);
            doc.setUserId(userId);
            doc.setType(type);
            doc.setTitle(title);
            doc.setContent(content);
            doc.setLink(link);
            doc.setRead(false);
            doc.setCreatedAt(LocalDateTime.now());
            repo.save(doc);
            return true;
        } catch (Exception e) {
            log.warn("写入站内消息失败: id={}, err={}", id, e.getMessage());
            return false;
        }
    }

    /** 消息列表（新→旧）+ 未读数。limit 上限 50。 */
    public Map<String, Object> list(long userId, int limit) {
        int cap = Math.max(1, Math.min(limit, MAX_LIMIT));
        List<NotificationDocument> all = repo.findByUserIdOrderByCreatedAtDesc(userId);
        List<NotificationDocument> items = all == null ? List.of()
                : all.size() > cap ? new ArrayList<>(all.subList(0, cap)) : all;
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("unread", unreadCount(userId));
        return out;
    }

    public long unreadCount(long userId) {
        return repo.countByUserIdAndReadFalse(userId);
    }

    /** 标记单条已读；仅本人消息可标记，不存在（或不属于本人）返回 false。 */
    public boolean markRead(long userId, String id) {
        NotificationDocument doc = repo.findByIdAndUserId(id, userId).orElse(null);
        if (doc == null) {
            return false;
        }
        if (!doc.isRead()) {
            doc.setRead(true);
            repo.save(doc);
        }
        return true;
    }

    /** 全部已读，返回本次标记数量。 */
    public long markAllRead(long userId) {
        List<NotificationDocument> unread = repo.findByUserIdAndReadFalseOrderByCreatedAtDesc(userId);
        if (unread == null || unread.isEmpty()) {
            return 0;
        }
        for (NotificationDocument doc : unread) {
            doc.setRead(true);
        }
        repo.saveAll(unread);
        return unread.size();
    }
}

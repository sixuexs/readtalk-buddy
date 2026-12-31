package com.backend.admin.service;

import com.backend.admin.model.AdminApiException;
import com.backend.admin.model.AdminUserRow;
import com.backend.admin.model.PageResult;
import com.backend.document.ConversationDocument;
import com.backend.document.UserProfileDocument;
import com.backend.repository.ConversationRepository;
import com.backend.repository.UserProfileRepository;
import com.backend.user.document.UserAccountDocument;
import com.backend.user.repository.UserAccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 后台用户管理服务（列表 / 详情 / 启用停用）。
 *
 * <p>用户来源 {@code user_account}（ID 为自增长整型，业务文档 userId 为 null 时按演示用户 1 处理）。
 * 启用状态变更会写审计；停用同时自增 tokenVersion，使用户端已签发 token 立即失效。
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AdminUserService {

    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 200;

    private static final String TARGET_TYPE = "user";
    private static final long LEGACY_DEFAULT_USER_ID = 1L;

    private final UserAccountRepository userRepo;
    private final ConversationRepository conversationRepo;
    private final UserProfileRepository profileRepo;
    private final AdminAuditService auditService;

    /** 分页查询用户：keyword 匹配用户名/昵称（不区分大小写），enabled 可选过滤。 */
    public PageResult<AdminUserRow> query(int page, int size, String keyword, Boolean enabled) {
        List<UserAccountDocument> all = nullSafe(userRepo.findAll());
        String normalizedKeyword = keyword == null ? null : keyword.trim().toLowerCase(Locale.ROOT);

        List<UserAccountDocument> filtered = all.stream()
                .filter(java.util.Objects::nonNull)
                .filter(u -> {
                    if (normalizedKeyword == null || normalizedKeyword.isEmpty()) {
                        return true;
                    }
                    String username = u.getUsername() == null ? "" : u.getUsername().toLowerCase(Locale.ROOT);
                    String nickname = u.getNickname() == null ? "" : u.getNickname().toLowerCase(Locale.ROOT);
                    return username.contains(normalizedKeyword) || nickname.contains(normalizedKeyword);
                })
                .filter(u -> enabled == null || u.isEnabled() == enabled)
                .sorted(Comparator
                        .comparing(UserAccountDocument::getCreatedAt,
                                Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(UserAccountDocument::getId,
                                Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();

        Stats stats = collectStats();
        List<AdminUserRow> rows = filtered.stream()
                .map(u -> toRow(u, stats))
                .toList();
        return PageResult.ofInMemory(rows, page, size);
    }

    /** 用户详情：{user: 列表行, profile: 完整画像文档（无则 null）}。 */
    public Map<String, Object> detail(long id) {
        UserAccountDocument account = requireUser(id);
        Stats stats = collectStats();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("user", toRow(account, stats));
        result.put("profile", stats.profiles.get(id));
        return result;
    }

    /** 启用/停用用户；停用使已签发 token 全部失效（tokenVersion 自增）。 */
    public AdminUserRow setEnabled(long id, boolean enabled, String operator, String ip) {
        UserAccountDocument account = requireUser(id);
        if (account.isEnabled() == enabled) {
            return toRow(account, collectStats());
        }
        account.setEnabled(enabled);
        if (!enabled) {
            account.setTokenVersion(account.getTokenVersion() + 1);
        }
        account.setUpdatedAt(LocalDateTime.now());
        userRepo.save(account);
        auditService.record(operator, enabled ? "user_enable" : "user_disable",
                TARGET_TYPE, String.valueOf(id), "enabled=" + enabled, ip);
        log.info("后台{}用户: id={}, username={}, by={}",
                enabled ? "启用" : "停用", id, account.getUsername(), operator);
        return toRow(account, collectStats());
    }

    // ──── 统计聚合 ────

    private Stats collectStats() {
        Stats stats = new Stats();

        for (ConversationDocument doc : nullSafe(conversationRepo.findAll())) {
            if (doc == null) {
                continue;
            }
            long[] counts = stats.conversations.computeIfAbsent(ownerOf(doc.getUserId()), k -> new long[2]);
            counts[0]++;
            if (doc.getScore() != null) {
                counts[1]++;
            }
        }
        for (UserProfileDocument profile : nullSafe(profileRepo.findAll())) {
            if (profile == null) {
                continue;
            }
            long owner = ownerOf(profile.getUserId());
            stats.profiles.put(owner, profile);
            stats.overallScores.put(owner, profile.getOverallScore());
        }
        return stats;
    }

    private AdminUserRow toRow(UserAccountDocument u, Stats stats) {
        long id = u.getId() == null ? 0L : u.getId();
        long[] conv = stats.conversations.getOrDefault(id, new long[2]);
        AdminUserRow row = new AdminUserRow();
        row.setId(u.getId());
        row.setUsername(u.getUsername());
        row.setNickname(u.getNickname());
        row.setAvatar(u.getAvatar());
        row.setEnabled(u.isEnabled());
        row.setCreatedAt(u.getCreatedAt());
        row.setUpdatedAt(u.getUpdatedAt());
        row.setLastLoginAt(u.getLastLoginAt());
        row.setConversationsTotal(conv[0]);
        row.setConversationsScored(conv[1]);
        row.setOverallScore(stats.overallScores.get(id));
        return row;
    }

    private UserAccountDocument requireUser(long id) {
        return userRepo.findById(id)
                .orElseThrow(() -> new AdminApiException(404, "用户不存在"));
    }

    private static long ownerOf(Long docUserId) {
        return docUserId == null ? LEGACY_DEFAULT_USER_ID : docUserId;
    }

    private static <T> List<T> nullSafe(List<T> list) {
        return list == null ? List.of() : list;
    }

    private static final class Stats {
        private final Map<Long, long[]> conversations = new HashMap<>();
        private final Map<Long, UserProfileDocument> profiles = new HashMap<>();
        private final Map<Long, Integer> overallScores = new HashMap<>();
    }
}

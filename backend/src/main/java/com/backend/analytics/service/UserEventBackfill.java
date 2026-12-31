package com.backend.analytics.service;

import com.backend.analytics.UserEventTypes;
import com.backend.analytics.document.UserEventDocument;
import com.backend.analytics.repository.UserEventRepository;
import com.backend.document.ConversationDocument;
import com.backend.repository.ConversationRepository;
import com.backend.user.document.UserAccountDocument;
import com.backend.user.repository.UserAccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 用户行为事件历史回填（启动时执行一次，幂等）。
 *
 * <p>上线前只有会话数据，没有过程事件；为了让活跃分析页一打开就有历史序列，
 * 按以下规则从已有会话推导事件（确定性 _id 防重复）：
 * <ul>
 *   <li>每场会话：createdAt → {@code session_start}；有评分 → updatedAt（缺失/异常时
 *       createdAt+8 分钟）→ {@code session_scored}；</li>
 *   <li>每个存在训练行为的自然日生成一条 {@code login}（历史上无法区分登录与训练，
 *       该近似仅用于活跃趋势，接入实时登录事件后以真实 login 为准）；</li>
 *   <li>账号 lastLoginAt 若不在已有活跃日，也补一条 login。</li>
 * </ul>
 * 完成标记存于 analytics_meta 集合；库中没有任何账号与会话时不打标记，待有数据后下次启动再回填。
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class UserEventBackfill implements ApplicationRunner {

    static final String MARKER_COLLECTION = "analytics_meta";
    static final String MARKER_ID = "user_event_backfill_v1";
    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final UserAccountRepository userRepo;
    private final ConversationRepository conversationRepo;
    private final UserEventRepository eventRepo;
    private final MongoTemplate mongoTemplate;

    @Override
    public void run(ApplicationArguments args) {
        try {
            backfillIfNeeded();
        } catch (Exception e) {
            // 回填失败不阻断应用启动
            log.warn("用户行为事件历史回填失败（跳过）: {}", e.getMessage());
        }
    }

    /** 幂等回填；已执行过直接返回。 */
    public int backfillIfNeeded() {
        if (mongoTemplate.exists(Query.query(Criteria.where("_id").is(MARKER_ID)), MARKER_COLLECTION)) {
            return 0;
        }
        List<UserAccountDocument> users = userRepo.findAll();
        List<ConversationDocument> conversations = conversationRepo.findAll();
        boolean hasUsers = users != null && users.stream().anyMatch(u -> u != null && u.getId() != null);
        boolean hasConversations = conversations != null && conversations.stream()
                .anyMatch(c -> c != null && c.getCreatedAt() != null && c.getUserId() != null);
        if (!hasUsers && !hasConversations) {
            // 空库：等种子数据就绪后的下次启动再回填
            return 0;
        }

        LocalDateTime now = LocalDateTime.now();
        Map<Long, UserAccountDocument> userById = new HashMap<>();
        for (UserAccountDocument u : users == null ? List.<UserAccountDocument>of() : users) {
            if (u != null && u.getId() != null) {
                userById.put(u.getId(), u);
            }
        }

        List<ConversationDocument> sorted = new ArrayList<>();
        if (conversations != null) {
            for (ConversationDocument c : conversations) {
                if (c != null && c.getId() != null && c.getUserId() != null && c.getCreatedAt() != null
                        && userById.containsKey(c.getUserId())) {
                    sorted.add(c);
                }
            }
        }
        sorted.sort(Comparator.comparing(ConversationDocument::getCreatedAt));

        List<UserEventDocument> candidates = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();

        for (ConversationDocument c : sorted) {
            Long uid = c.getUserId();
            LocalDateTime start = c.getCreatedAt().isAfter(now) ? now : c.getCreatedAt();

            String dayKey = start.format(DAY_FMT);
            String loginId = "bf-login-" + uid + "-" + dayKey;
            if (seenIds.add(loginId)) {
                candidates.add(bfEvent(loginId, uid, UserEventTypes.LOGIN, null, start));
            }

            String startId = "bf-start-" + c.getId();
            if (seenIds.add(startId)) {
                candidates.add(bfEvent(startId, uid, UserEventTypes.SESSION_START, c.getTheme(), start));
            }

            if (c.getScore() != null) {
                LocalDateTime scoredAt = c.getUpdatedAt() != null && !c.getUpdatedAt().isBefore(start)
                        ? c.getUpdatedAt() : start.plusMinutes(8);
                if (scoredAt.isAfter(now)) {
                    scoredAt = now;
                }
                String scoredId = "bf-scored-" + c.getId();
                if (seenIds.add(scoredId)) {
                    candidates.add(bfEvent(scoredId, uid, UserEventTypes.SESSION_SCORED, c.getTheme(), scoredAt));
                }
            }
        }

        for (UserAccountDocument u : userById.values()) {
            LocalDateTime last = u.getLastLoginAt();
            if (last == null) {
                continue;
            }
            if (last.isAfter(now)) {
                last = now;
            }
            String loginId = "bf-login-" + u.getId() + "-" + last.format(DAY_FMT);
            if (seenIds.add(loginId)) {
                candidates.add(bfEvent(loginId, u.getId(), UserEventTypes.LOGIN, null, last));
            }
        }

        int saved = 0;
        for (UserEventDocument ev : candidates) {
            if (!eventRepo.existsById(ev.getId())) {
                eventRepo.save(ev);
                saved++;
            }
        }

        mongoTemplate.save(new Document("_id", MARKER_ID)
                .append("finishedAt", new Date())
                .append("candidates", candidates.size())
                .append("saved", saved), MARKER_COLLECTION);
        log.info("用户行为事件回填完成: candidates={}, saved={}", candidates.size(), saved);
        return saved;
    }

    private static UserEventDocument bfEvent(String id, Long userId, String event, String target, LocalDateTime at) {
        UserEventDocument doc = new UserEventDocument();
        doc.setId(id);
        doc.setUserId(userId);
        doc.setEvent(event);
        doc.setTarget(target);
        doc.setPlatform("backfill");
        doc.setCreatedAt(at);
        return doc;
    }
}
